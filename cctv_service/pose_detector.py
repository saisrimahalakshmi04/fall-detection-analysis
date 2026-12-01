"""
Human Pose Estimation, Posture Analysis & Action Recognition using YOLO Pose
Detects:
- Person standing
- Person sitting
- Person kneeling
- Person falling
- Safe fall
- Right hand raised
- Left hand raised
- Both hands raised
Draws real-time skeletons, bounding boxes, and action labels over the live CCTV video.
"""

import math
import os
import time
import logging
import numpy as np
import cv2

try:
    from ultralytics import YOLO
    HAVE_YOLO = True
except ImportError:
    HAVE_YOLO = False

from config import YOLO_MODEL_NAME, INFERENCE_DEVICE, POSE_CONFIDENCE_THRESHOLD, MODELS_DIR

logger = logging.getLogger("PoseDetector")


def is_kneeling_geometry(inclination_angle, height, bbox_bottom, hip_y, knee_y, ankle_y):
    """True when torso is upright, knees sit near ankle/bottom level, and hips are above knees."""
    if inclination_angle >= 34.0 or knee_y is None or ankle_y is None:
        return False
    return (
        abs(ankle_y - knee_y) < (height * 0.20)
        and (bbox_bottom - knee_y) < (height * 0.26)
        and (knee_y - hip_y) > (height * 0.14)
    )


def is_sitting_geometry(inclination_angle, height, aspect_ratio, torso_length, hip_y, knee_y, ankle_y):
    """True when torso is upright and thighs are horizontal (hip-to-knee dy << shin/torso)."""
    if inclination_angle >= 38.0 or knee_y is None:
        return False
    thigh_dy = abs(knee_y - hip_y)
    if ankle_y is not None:
        shin_dy = ankle_y - knee_y
        return shin_dy > (height * 0.10) and thigh_dy < min(height * 0.18, shin_dy * 0.60)
    return thigh_dy < min(height * 0.16, torso_length * 0.45) and aspect_ratio > 0.55


class PersonPose:
    """Represents detected keypoints, posture metrics, and recognized actions for one person"""
    def __init__(self, bbox, keypoints, confidence):
        self.bbox = bbox  # [x1, y1, x2, y2]
        self.keypoints = keypoints  # Array of (x, y, conf) for 17 COCO landmarks
        self.confidence = confidence

        x1, y1, x2, y2 = bbox
        self.width = max(1.0, float(x2 - x1))
        self.height = max(1.0, float(y2 - y1))
        self.aspect_ratio = self.width / self.height
        self.centroid = ((x1 + x2) / 2.0, (y1 + y2) / 2.0)

        # Robust joint midpoints (handles side-view single-side occlusion)
        self.head_pt = self._resolve_head()
        self.shoulder_pt = self._mid_point(5, 6)
        self.hip_pt = self._mid_point(11, 12)
        self.knee_pt = self._mid_point(13, 14)
        self.ankle_pt = self._mid_point(15, 16)
        self.has_torso_kpts = (self.shoulder_pt is not None and self.hip_pt is not None)

        self.head_y = self.head_pt[1] if self.head_pt is not None else float(y1)
        self.shoulder_y = self.shoulder_pt[1] if self.shoulder_pt is not None else float(y1 + self.height * 0.2)
        self.hip_y = self.hip_pt[1] if self.hip_pt is not None else float(y1 + self.height * 0.55)
        self.knee_y = self.knee_pt[1] if self.knee_pt is not None else None
        self.ankle_y = self.ankle_pt[1] if self.ankle_pt is not None else None

        self.torso_length = (
            abs(self.hip_pt[1] - self.shoulder_pt[1])
            if self.has_torso_kpts
            else self.height * 0.38
        )

        # Torso inclination angle from vertical axis (0° = upright, 90° = horizontal)
        self.inclination_angle = self._calculate_body_angle()

        # Hand gesture recognition
        self.hand_gesture = self._detect_hand_gestures()

        # Posture classification
        self.posture = self._classify_posture()

    def _mid_point(self, idx_a, idx_b, min_conf=0.25):
        if len(self.keypoints) <= max(idx_a, idx_b):
            return None
        pa = self.keypoints[idx_a]
        pb = self.keypoints[idx_b]
        valid_a = pa[2] > min_conf
        valid_b = pb[2] > min_conf
        if valid_a and valid_b:
            return ((float(pa[0]) + float(pb[0])) / 2.0, (float(pa[1]) + float(pb[1])) / 2.0)
        if valid_a:
            return (float(pa[0]), float(pa[1]))
        if valid_b:
            return (float(pb[0]), float(pb[1]))
        return None

    def _resolve_head(self, min_conf=0.25):
        if len(self.keypoints) >= 5:
            if self.keypoints[0][2] > min_conf:
                return (float(self.keypoints[0][0]), float(self.keypoints[0][1]))
            eyes = self._mid_point(1, 2, min_conf)
            if eyes is not None:
                return eyes
            ears = self._mid_point(3, 4, min_conf)
            if ears is not None:
                return ears
        return None

    def _calculate_body_angle(self):
        """Calculates torso inclination angle from vertical in degrees"""
        if self.has_torso_kpts:
            dx = self.shoulder_pt[0] - self.hip_pt[0]
            dy = self.shoulder_pt[1] - self.hip_pt[1]
            angle_rad = math.atan2(abs(dx), abs(dy) + 1e-5)
            return math.degrees(angle_rad)

        # Fallback using bounding box aspect ratio when torso keypoints are occluded
        if self.aspect_ratio > 1.25:
            return 75.0
        elif self.aspect_ratio < 0.65:
            return 15.0
        return 40.0

    def _detect_hand_gestures(self):
        """
        Detects raised hands:
        Wrist Y coordinate significantly higher (smaller Y value in image) than corresponding shoulder.
        """
        if len(self.keypoints) < 11:
            return "None"

        ls = self.keypoints[5]   # Left shoulder
        rs = self.keypoints[6]   # Right shoulder
        lw = self.keypoints[9]   # Left wrist
        rw = self.keypoints[10]  # Right wrist

        left_raised = False
        right_raised = False

        # Threshold: wrist at least 20px or 8% of person height above shoulder
        raise_threshold = max(20.0, self.height * 0.08)

        if lw[2] > 0.25 and ls[2] > 0.20:
            if lw[1] < (ls[1] - raise_threshold):
                left_raised = True

        if rw[2] > 0.25 and rs[2] > 0.20:
            if rw[1] < (rs[1] - raise_threshold):
                right_raised = True

        if left_raised and right_raised:
            return "Both hands raised"
        elif right_raised:
            return "Right hand raised"
        elif left_raised:
            return "Left hand raised"
        return "None"

    def _classify_posture(self):
        """
        Static posture classification based on joint geometry:
        - Person standing
        - Person sitting
        - Person kneeling
        - Person lying down
        """
        # Lying down: requires significant torso tilt (or wide box when torso keypoints unavailable)
        if self.inclination_angle >= 50.0 or (
            self.aspect_ratio >= 1.25 and (not self.has_torso_kpts or self.inclination_angle >= 36.0)
        ):
            return "Person lying down"

        if is_kneeling_geometry(self.inclination_angle, self.height, self.bbox[3], self.hip_y, self.knee_y, self.ankle_y):
            return "Person kneeling"

        if is_sitting_geometry(
            self.inclination_angle,
            self.height,
            self.aspect_ratio,
            self.torso_length,
            self.hip_y,
            self.knee_y,
            self.ankle_y,
        ):
            return "Person sitting"

        return "Person standing"


class PoseDetector:
    def __init__(self, model_path=None, device=INFERENCE_DEVICE):
        self.device = device
        self.model = None

        # Try designated models directory first
        target_model = model_path or os.path.join(MODELS_DIR, YOLO_MODEL_NAME)
        if not os.path.exists(target_model):
            # Check current working directory
            if os.path.exists(YOLO_MODEL_NAME):
                target_model = YOLO_MODEL_NAME

        if HAVE_YOLO:
            try:
                logger.info(f"Loading YOLO Pose model from {target_model}...")
                self.model = YOLO(target_model)
                logger.info("YOLO Pose model loaded successfully.")
            except Exception as e:
                logger.warning(f"Failed to load YOLO model: {e}. Falling back to kinematic analyzer.")
                self.model = None
        else:
            logger.warning("ultralytics package not installed. Running in kinematic fallback mode.")

    def detect(self, frame):
        """
        Runs human pose estimation on an OpenCV BGR frame.
        Returns a list of PersonPose instances.
        """
        if frame is None or frame.size == 0:
            return []

        persons = []

        if self.model is not None:
            try:
                results = self.model(
                    frame,
                    imgsz=480,
                    verbose=False,
                    device=self.device,
                    conf=POSE_CONFIDENCE_THRESHOLD,
                )
                for r in results:
                    if r.boxes is None or r.keypoints is None:
                        continue
                    boxes = r.boxes.xyxy.cpu().numpy()
                    confs = r.boxes.conf.cpu().numpy()
                    kpts = r.keypoints.data.cpu().numpy()

                    for i in range(len(boxes)):
                        bbox = boxes[i].tolist()
                        conf = float(confs[i])
                        person_kpts = kpts[i].tolist()
                        persons.append(PersonPose(bbox, person_kpts, conf))
                return persons
            except Exception as e:
                logger.error(f"Inference error in YOLO: {e}")

        # Fallback contour detector if YOLO unavailable
        return self._detect_fallback(frame)

    def _detect_fallback(self, frame):
        """Kinematic contour person detector fallback"""
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
        blur = cv2.GaussianBlur(gray, (21, 21), 0)
        _, thresh = cv2.threshold(blur, 50, 255, cv2.THRESH_BINARY)
        contours, _ = cv2.findContours(thresh, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)

        persons = []
        h, w = frame.shape[:2]
        min_area = (h * w) * 0.02

        for cnt in contours:
            if cv2.contourArea(cnt) > min_area:
                x, y, cw, ch = cv2.boundingRect(cnt)
                bbox = [float(x), float(y), float(x + cw), float(y + ch)]
                persons.append(PersonPose(bbox, [], 0.50))
        return persons

    def draw_overlays(self, frame, persons, tracks_map=None, status_banner=None, is_alert=False):
        """
        Renders bounding boxes, complete human skeleton lines, posture labels,
        hand gestures, and real-time top HUD status banner over the video frame.
        """
        out = frame.copy()
        h, w = out.shape[:2]

        # COCO skeleton connectivity pairs (pairs of keypoint indices)
        skeleton_connections = [
            # Head / Face
            (0, 1), (0, 2), (1, 3), (2, 4),
            # Arms
            (5, 7), (7, 9),   # Left arm (shoulder -> elbow -> wrist)
            (6, 8), (8, 10),  # Right arm (shoulder -> elbow -> wrist)
            # Torso
            (5, 6),           # Shoulders
            (5, 11), (6, 12), # Shoulder to hip
            (11, 12),         # Hips
            # Legs
            (11, 13), (13, 15), # Left leg (hip -> knee -> ankle)
            (12, 14), (14, 16)  # Right leg (hip -> knee -> ankle)
        ]

        for i, p in enumerate(persons):
            x1, y1, x2, y2 = [int(v) for v in p.bbox]

            # Determine posture label and color from tracker if available
            track_label = p.posture
            track_state = "NORMAL"
            if tracks_map and i < len(tracks_map):
                t = tracks_map[i]
                track_label = getattr(t, 'movement_label', p.posture)
                track_state = getattr(t, 'state', 'NORMAL')

            # Color scheme (check Safe fall / Lying down BEFORE generic fall substring):
            # - Bright Red: FALL_CONFIRMED
            # - Orange-Red: FALL_IN_PROGRESS
            # - Amber: FALL_SUSPECTED / Safe fall / Lying down
            # - Cyan: Hand Raised
            # - Deep Sky Blue: Sitting / Kneeling / Bending
            # - Emerald Green: Standing / Normal / Recovery
            label_lower = track_label.lower()
            if track_state == "FALL_CONFIRMED":
                box_color = (0, 0, 240)      # Bright Red
                line_thickness = 3
            elif track_state == "FALL_IN_PROGRESS":
                box_color = (0, 80, 255)     # Orange-Red
                line_thickness = 3
            elif track_state == "FALL_SUSPECTED" or "safe fall" in label_lower or "lying down" in label_lower:
                box_color = (0, 165, 255)    # Amber / Orange
                line_thickness = 2
            elif p.hand_gesture != "None":
                box_color = (255, 190, 0)    # Cyan / Sky Blue
                line_thickness = 2
            elif "sitting" in label_lower or "kneeling" in label_lower or "bending" in label_lower:
                box_color = (255, 140, 0)    # Deep Sky Blue
                line_thickness = 2
            else:
                box_color = (0, 230, 115)    # Emerald Green
                line_thickness = 2

            # 1. Draw Bounding Box
            cv2.rectangle(out, (x1, y1), (x2, y2), box_color, line_thickness)

            # 2. Draw Skeleton Lines
            if p.keypoints and len(p.keypoints) >= 17:
                for idx1, idx2 in skeleton_connections:
                    pt1 = p.keypoints[idx1]
                    pt2 = p.keypoints[idx2]
                    if pt1[2] > 0.25 and pt2[2] > 0.25:
                        p1 = (int(pt1[0]), int(pt1[1]))
                        p2 = (int(pt2[0]), int(pt2[1]))
                        # Skeleton limb line
                        cv2.line(out, p1, p2, (0, 245, 255), 2, cv2.LINE_AA)

                # Draw joint landmark circles
                for kpt in p.keypoints:
                    if kpt[2] > 0.25:
                        cv2.circle(out, (int(kpt[0]), int(kpt[1])), 4, (255, 255, 0), -1, cv2.LINE_AA)
                        cv2.circle(out, (int(kpt[0]), int(kpt[1])), 5, (0, 0, 0), 1, cv2.LINE_AA)

            # 3. Draw Posture & Action Tag Badge above Person
            tag_text = track_label
            if p.hand_gesture != "None":
                tag_text += f" | {p.hand_gesture}"

            # Badge background pill
            font = cv2.FONT_HERSHEY_SIMPLEX
            font_scale = 0.45
            (tw, th), baseline = cv2.getTextSize(tag_text, font, font_scale, 1)
            badge_y = max(th + 10, y1 - 6)
            cv2.rectangle(out, (x1, badge_y - th - 6), (x1 + tw + 10, badge_y + 4), (20, 20, 20), -1)
            cv2.rectangle(out, (x1, badge_y - th - 6), (x1 + tw + 10, badge_y + 4), box_color, 1)
            cv2.putText(out, tag_text, (x1 + 5, badge_y - 2), font, font_scale, (255, 255, 255), 1, cv2.LINE_AA)

        # 4. Top Real-Time CCTV HUD Status Banner
        banner_h = 36
        banner_bg = (0, 0, 180) if is_alert else (20, 28, 42)
        cv2.rectangle(out, (0, 0), (w, banner_h), banner_bg, -1)
        if is_alert:
            cv2.rectangle(out, (2, 2), (w - 3, h - 3), (0, 0, 240), 4)

        # Status text
        current_time = time.strftime("%H:%M:%S")
        hud_text = status_banner or f"TAPO C200 · LIVING ROOM | CCTV AI ACTIVE | {current_time}"
        cv2.putText(out, hud_text, (14, 24), cv2.FONT_HERSHEY_SIMPLEX, 0.55, (255, 255, 255), 2, cv2.LINE_AA)

        # Draw red blinking LIVE indicator on right side
        cv2.circle(out, (w - 75, 18), 5, (0, 0, 255), -1, cv2.LINE_AA)
        cv2.putText(out, "LIVE", (w - 62, 23), cv2.FONT_HERSHEY_SIMPLEX, 0.45, (255, 255, 255), 1, cv2.LINE_AA)

        return out
