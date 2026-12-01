"""
Multi-Person Temporal Tracker & Fall Detection State Machine
Distinguishes genuine falls (sideways, forward, backward, chair collapse) from
sitting, bending, kneeling, safe fall, and controlled lying down.
"""

import time
import math
from collections import deque
from config import (
    TEMPORAL_WINDOW_FRAMES,
    HORIZONTAL_ASPECT_RATIO_THRESHOLD,
    BODY_INCLINATION_ANGLE_THRESHOLD,
    POST_IMPACT_INACTIVITY_FRAMES,
    ALERT_COOLDOWN_SECONDS,
)
from pose_detector import is_sitting_geometry, is_kneeling_geometry


def _bbox_iou(box_a, box_b):
    ax1, ay1, ax2, ay2 = box_a
    bx1, by1, bx2, by2 = box_b
    ix1 = max(ax1, bx1)
    iy1 = max(ay1, by1)
    ix2 = min(ax2, bx2)
    iy2 = min(ay2, by2)
    iw = max(0.0, ix2 - ix1)
    ih = max(0.0, iy2 - iy1)
    inter = iw * ih
    if inter <= 0.0:
        return 0.0
    area_a = max(1.0, (ax2 - ax1) * (ay2 - ay1))
    area_b = max(1.0, (bx2 - bx1) * (by2 - by1))
    return inter / (area_a + area_b - inter)


class PersonTrack:
    """Tracks a single person over time with baseline calibration and a 5-stage fall state machine."""

    def __init__(self, track_id, initial_pose):
        self.track_id = track_id
        self.history = deque(maxlen=TEMPORAL_WINDOW_FRAMES)
        self.state = "NORMAL"  # NORMAL, FALL_SUSPECTED, FALL_IN_PROGRESS, FALL_CONFIRMED, RECOVERY
        self.state_counter = 0
        self.recovery_upright_frames = 0
        self.last_seen = time.time()
        self.last_alert_time = 0.0

        # Dynamic baseline calibration (in pixels, updated during upright standing)
        self.baseline_standing_height = 0.0
        self.baseline_torso_length = 0.0
        self.last_upright_time = 0.0
        self.fall_suspected_time = 0.0
        self.fall_in_progress_time = 0.0
        self.fall_confirmed_time = 0.0
        self.recovery_time = 0.0
        self.peak_fall_velocity = 0.0

        # Current classification description
        self.movement_label = "Person standing"
        self.hand_gesture = "None"
        self.fall_confidence = 0.0

        self.update(initial_pose)

    def update(self, pose):
        now = time.time()
        self.last_seen = now
        self.hand_gesture = pose.hand_gesture

        cx, cy = pose.centroid
        self.history.append({
            "timestamp": now,
            "bbox": pose.bbox,
            "width": pose.width,
            "height": pose.height,
            "centroid": (cx, cy),
            "centroid_y": cy,
            "head_y": pose.head_y,
            "shoulder_y": pose.shoulder_y,
            "hip_y": pose.hip_y,
            "knee_y": pose.knee_y,
            "ankle_y": pose.ankle_y,
            "torso_length": pose.torso_length,
            "has_torso_kpts": pose.has_torso_kpts,
            "aspect_ratio": pose.aspect_ratio,
            "angle": pose.inclination_angle,
            "keypoints": pose.keypoints,
            "confidence": pose.confidence,
            "static_posture": pose.posture,
            "hand_gesture": pose.hand_gesture,
        })

        self._evaluate_state()

    def _find_recent_reference(self, now):
        """Returns a sample from 120ms-550ms ago for short-horizon velocity, or oldest available."""
        for sample in self.history:
            age = now - sample["timestamp"]
            if 0.12 <= age <= 0.55:
                return sample
        return self.history[0]

    def _evaluate_state(self):
        latest = self.history[-1]
        now = latest["timestamp"]
        angle = latest["angle"]
        ar = latest["aspect_ratio"]
        height = latest["height"]
        torso_len = latest["torso_length"]
        has_torso = latest["has_torso_kpts"]
        hip_y = latest["hip_y"]
        knee_y = latest["knee_y"]
        ankle_y = latest["ankle_y"]

        # 1. Calibrate upright standing baseline (EMA)
        legs_extended = (
            knee_y is None
            or (ankle_y is None and (knee_y - hip_y) > height * 0.14)
            or (ankle_y is not None and (knee_y - hip_y) > max(height * 0.14, (ankle_y - knee_y) * 0.55))
        )
        is_upright_now = (
            angle < 28.0
            and legs_extended
            and (has_torso or ar < 0.95)
        )
        if is_upright_now:
            if self.baseline_standing_height <= 0.0:
                self.baseline_standing_height = height
            else:
                self.baseline_standing_height = 0.94 * self.baseline_standing_height + 0.06 * height

            if has_torso:
                if self.baseline_torso_length <= 0.0:
                    self.baseline_torso_length = torso_len
                else:
                    self.baseline_torso_length = 0.94 * self.baseline_torso_length + 0.06 * torso_len

            self.last_upright_time = now

        if len(self.history) < 3:
            self.state = "NORMAL"
            self.movement_label = latest.get("static_posture", "Person standing")
            return

        # 2. Multi-point vertical downward velocity normalized by baseline standing height
        ref = self._find_recent_reference(now)
        dt = max(0.04, now - ref["timestamp"])
        norm_h = max(self.baseline_standing_height, height, 60.0)

        dy_center = (latest["centroid_y"] - ref["centroid_y"]) / norm_h
        dy_hip = (latest["hip_y"] - ref["hip_y"]) / norm_h
        dy_shoulder = (latest["shoulder_y"] - ref["shoulder_y"]) / norm_h
        dy_head = (latest["head_y"] - ref["head_y"]) / norm_h

        center_vel = max(0.0, dy_center / dt)
        hip_vel = max(0.0, dy_hip / dt)
        shoulder_vel = max(0.0, dy_shoulder / dt)
        head_vel = max(0.0, dy_head / dt)
        peak_downward_vel = max(center_vel, hip_vel, shoulder_vel, head_vel)
        max_dy = max(dy_center, dy_hip, dy_shoulder, dy_head)

        # 3. Fallen / Collapsed Geometry Detection (Sideways, Forward & Backward)
        height_drop_ratio = (
            1.0 - (height / self.baseline_standing_height)
            if self.baseline_standing_height > 40.0
            else 0.0
        )
        torso_compressed = (
            has_torso
            and (
                (self.baseline_torso_length > 15.0 and torso_len < self.baseline_torso_length * 0.52)
                or torso_len < (norm_h * 0.19)
            )
            and (height_drop_ratio >= 0.32 or angle >= 38.0)
        )
        is_sideways_horizontal = (
            angle >= BODY_INCLINATION_ANGLE_THRESHOLD
            or (
                ar >= HORIZONTAL_ASPECT_RATIO_THRESHOLD
                and (angle >= 36.0 or not has_torso or height_drop_ratio >= 0.35)
            )
        )
        is_floor_collapse = (
            dy_hip > 0.22
            and (height_drop_ratio >= 0.38 or angle >= 42.0)
        )
        is_fallen_geometry = is_sideways_horizontal or torso_compressed or is_floor_collapse

        # 4. Normal Activity Discrimination (Sitting, Kneeling, Bending)
        is_sitting = self._is_sitting(latest, is_fallen_geometry)
        is_kneeling = (not is_sitting) and self._is_kneeling(latest, is_fallen_geometry)
        is_bending = (
            not is_fallen_geometry
            and not is_sitting
            and not is_kneeling
            and (28.0 <= angle < 52.0)
            and peak_downward_vel < 0.32
            and (knee_y is None or (knee_y - hip_y) > height * 0.12)
        )

        # Recent upright context (allows falls from standing, walking, or elevated sitting)
        was_recently_upright = (
            self.last_upright_time == 0.0  # first few frames after track creation
            or (now - self.last_upright_time) <= 4.0
        )

        # 5. State Machine Transitions
        if self.state == "NORMAL":
            # Controlled slow lying down / safe fall
            if is_fallen_geometry:
                if 0.10 < peak_downward_vel < 0.34:
                    self.movement_label = "Safe fall"
                else:
                    self.movement_label = "Person lying down"
                return

            # Sudden downward acceleration spike from an upright/elevated posture
            is_descent_spike = (
                peak_downward_vel >= 0.42
                or (hip_vel >= 0.30 and shoulder_vel >= 0.34)
                or (max_dy >= 0.22 and angle >= 34.0)
            )
            if (
                is_descent_spike
                and was_recently_upright
                and not is_sitting
                and not is_kneeling
                and not is_bending
                and (now - self.last_alert_time > 5.0)
            ):
                self.state = "FALL_SUSPECTED"
                self.fall_suspected_time = now
                self.peak_fall_velocity = peak_downward_vel
                self.state_counter = 1
                self.movement_label = "Possible fall"
                return

        elif self.state == "FALL_SUSPECTED":
            elapsed = now - self.fall_suspected_time
            self.peak_fall_velocity = max(self.peak_fall_velocity, peak_downward_vel)

            if elapsed <= 1.4:
                is_continuing = (
                    is_fallen_geometry
                    or (peak_downward_vel >= 0.25 and angle >= 32.0)
                    or max_dy >= 0.26
                )
                if is_continuing:
                    self.state = "FALL_IN_PROGRESS"
                    self.fall_in_progress_time = now
                    self.state_counter = 1 if is_fallen_geometry else 0
                    self.movement_label = "Person falling"
                    return
                if is_upright_now and elapsed > 0.45:
                    self.state = "RECOVERY"
                    self.recovery_time = now
                    self.movement_label = "Recovering / Standing"
                    return
                self.movement_label = "Possible fall"
                return
            else:
                # Timed out without reaching fall geometry
                self.state = "NORMAL"
                self.state_counter = 0

        elif self.state == "FALL_IN_PROGRESS":
            elapsed = now - self.fall_in_progress_time
            self.peak_fall_velocity = max(self.peak_fall_velocity, peak_downward_vel)

            if elapsed <= 2.2:
                if is_fallen_geometry:
                    self.state_counter += 1
                    if self.state_counter >= POST_IMPACT_INACTIVITY_FRAMES:
                        self.state = "FALL_CONFIRMED"
                        self.fall_confirmed_time = now
                        self.recovery_upright_frames = 0
                        vel_bonus = min(0.12, self.peak_fall_velocity * 0.12)
                        self.fall_confidence = min(0.98, max(0.84, float(latest["confidence"]) * 0.5 + 0.42 + vel_bonus))
                        self.movement_label = f"FALL CONFIRMED ({int(self.fall_confidence * 100)}%)"
                        return
                elif is_upright_now and elapsed > 0.40:
                    # Stumbled or crouched briefly, then recovered upright
                    self.state = "RECOVERY"
                    self.recovery_time = now
                    self.state_counter = 0
                    self.movement_label = "Recovering / Standing"
                    return

                self.movement_label = "Person falling"
                return
            else:
                if is_fallen_geometry:
                    self.state = "FALL_CONFIRMED"
                    self.fall_confirmed_time = now
                    self.recovery_upright_frames = 0
                    self.fall_confidence = min(0.95, max(0.82, float(latest["confidence"]) * 0.5 + 0.40))
                    self.movement_label = f"FALL CONFIRMED ({int(self.fall_confidence * 100)}%)"
                else:
                    self.state = "NORMAL"
                    self.state_counter = 0
                return

        elif self.state == "FALL_CONFIRMED":
            # Keep alert latched until the person genuinely stands back up for consecutive frames
            if is_upright_now and (now - self.fall_confirmed_time) > 2.5:
                self.recovery_upright_frames += 1
                if self.recovery_upright_frames >= 3:
                    self.state = "RECOVERY"
                    self.recovery_time = now
                    self.movement_label = "Recovering / Standing"
            else:
                self.recovery_upright_frames = 0
            return

        elif self.state == "RECOVERY":
            if (now - self.recovery_time) > 0.7:
                self.state = "NORMAL"
                self.state_counter = 0
            else:
                self.movement_label = "Recovering / Standing"
                return

        # 6. Normal posture label output
        if is_kneeling:
            self.movement_label = "Person kneeling"
        elif is_sitting:
            self.movement_label = "Person sitting"
        elif is_bending:
            self.movement_label = "Person bending"
        elif is_fallen_geometry:
            self.movement_label = "Person lying down"
        else:
            self.movement_label = "Person standing"

    def _is_sitting(self, frame_data, is_fallen_geometry):
        """Sitting requires non-fallen geometry + upright sitting thigh/shin ratio."""
        if is_fallen_geometry:
            return False
        if frame_data["knee_y"] is not None:
            return is_sitting_geometry(
                frame_data["angle"],
                frame_data["height"],
                frame_data["aspect_ratio"],
                frame_data["torso_length"],
                frame_data["hip_y"],
                frame_data["knee_y"],
                frame_data["ankle_y"],
            )
        return frame_data.get("static_posture") == "Person sitting"

    def _is_kneeling(self, frame_data, is_fallen_geometry):
        """Kneeling requires non-fallen geometry + upright kneeling joint layout."""
        if is_fallen_geometry:
            return False
        if frame_data["knee_y"] is not None and frame_data["ankle_y"] is not None:
            return is_kneeling_geometry(
                frame_data["angle"],
                frame_data["height"],
                frame_data["bbox"][3],
                frame_data["hip_y"],
                frame_data["knee_y"],
                frame_data["ankle_y"],
            )
        return frame_data.get("static_posture") == "Person kneeling"

    def can_trigger_alert(self):
        return (time.time() - self.last_alert_time) >= ALERT_COOLDOWN_SECONDS

    def mark_alert_dispatched(self):
        self.last_alert_time = time.time()


class TemporalTracker:
    """Manages tracking across multiple persons in a video stream."""

    def __init__(self):
        self.tracks = {}
        self.next_id = 1

    def update(self, detected_poses):
        """
        Matches each detected pose 1-to-1 to existing tracks using IoU + centroid proximity.
        Returns a list of PersonTrack aligned 1-to-1 with `detected_poses`.
        """
        now = time.time()
        matched_track_ids = set()
        aligned_tracks = []

        for pose in detected_poses:
            cx, cy = pose.centroid
            best_track_id = None
            best_score = float("inf")

            for tid, track in self.tracks.items():
                if tid in matched_track_ids:
                    continue
                last_sample = track.history[-1]
                tcx, tcy = last_sample["centroid"]
                dist = math.hypot(cx - tcx, cy - tcy)
                iou = _bbox_iou(pose.bbox, last_sample["bbox"])
                max_dist = max(130.0, pose.width * 1.6, last_sample["width"] * 1.6)

                if iou > 0.15 or dist < max_dist:
                    # Lower score is better: reward IoU strongly, penalize normalized distance
                    score = (dist / max_dist) - (iou * 1.5)
                    if score < best_score:
                        best_score = score
                        best_track_id = tid

            if best_track_id is not None:
                track = self.tracks[best_track_id]
                track.update(pose)
                matched_track_ids.add(best_track_id)
                aligned_tracks.append(track)
            else:
                new_track = PersonTrack(self.next_id, pose)
                self.tracks[self.next_id] = new_track
                matched_track_ids.add(self.next_id)
                aligned_tracks.append(new_track)
                self.next_id += 1

        # Purge stale tracks (not seen for > 3.0 seconds)
        stale = [tid for tid, t in self.tracks.items() if (now - t.last_seen) > 3.0]
        for tid in stale:
            del self.tracks[tid]

        return aligned_tracks
