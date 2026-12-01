"""
Dedicated Camera Stream Worker Thread
Handles RTSP connection, auto-reconnection, real-time pose inference,
HLS segment streaming, pre/post incident evidence recording, and PHP backend syncing.
"""

import os
import time
import re
import threading
import logging
from collections import deque
import cv2
import requests

from config import (
    BACKEND_BASE_URLS,
    SERVICE_SECRET_KEY,
    EVIDENCE_DIR,
    PRE_ROLL_BUFFER_SECONDS,
    POST_ROLL_RECORD_SECONDS,
    MAX_RECONNECT_DELAY_SECONDS,
    LOCAL_IP,
    STREAM_PORT
)
from temporal_tracker import TemporalTracker
from hls_streamer import HlsServer

logger = logging.getLogger("CameraWorker")

class CameraStreamWorker(threading.Thread):
    def __init__(self, camera_info, pose_detector):
        super().__init__(daemon=True)
        self.cam_id = str(camera_info.get("id"))
        self.camera_name = camera_info.get("camera_name", f"Camera {self.cam_id}")
        self.room_name = camera_info.get("room_name", "Living room")
        self.user_email = camera_info.get("user_email", "")
        self.raw_rtsp_url = camera_info.get("rtsp_url", "")
        # Sanitize unencoded @ inside password (e.g. sai@12345 -> sai%4012345)
        import urllib.parse
        m = re.match(r'^(rtsp://)([^:]+):(.+)@([^@/]+(?::\d+)?(?:/.*)?)$', self.raw_rtsp_url)
        if m:
            prefix, user, pwd, host_part = m.groups()
            if '@' in pwd and '%40' not in pwd:
                self.raw_rtsp_url = f"{prefix}{user}:{urllib.parse.quote(pwd, safe='')}@{host_part}"
        self.pose_detector = pose_detector

        self.temporal_tracker = TemporalTracker()
        self.hls_segmenter = HlsServer.get_or_create_segmenter(self.cam_id)
        
        self.is_running = True
        self.cap = None
        self.fps = 15
        self.resolution = "1280x720"

        # Thread-safe live frame & JPEG cache for zero-lag MJPEG streaming
        self.frame_lock = threading.Lock()
        self.frame_condition = threading.Condition(self.frame_lock)
        self.latest_raw_frame = None
        self.latest_annotated_frame = None
        self.latest_jpeg_bytes = None
        self.latest_jpeg_seq = 0
        self.latest_actions = {
            "posture": "Person standing",
            "hand_gesture": "None",
            "fall_state": "NORMAL",
            "persons_count": 0,
            "timestamp": ""
        }

        # Decoupled AI inference state (updated continuously by _inference_loop)
        self.ai_lock = threading.Lock()
        self.ai_persons = []
        self.ai_tracks = []
        self.ai_is_alert = False
        self.ai_primary_posture = "Monitoring (Area Clear)"
        self.ai_primary_hand = "None"
        self.ai_highest_state = "NORMAL"

        # Capture synchronization between _rtsp_reader_loop and processing
        self.cap_lock = threading.Lock()
        self.cap_condition = threading.Condition(self.cap_lock)
        self.captured_frame = None
        self.captured_seq = 0
        self.reader_alive = False

        # Circular buffer for pre-roll incident video
        self.pre_roll_buffer = deque(maxlen=self.fps * PRE_ROLL_BUFFER_SECONDS)
        self.post_roll_queue = []
        self.active_incident_context = None

        self.last_heartbeat_time = 0.0

    def get_latest_frame(self, annotated=True):
        """Thread-safe getter for the latest live video frame"""
        with self.frame_lock:
            if annotated and self.latest_annotated_frame is not None:
                return self.latest_annotated_frame.copy()
            elif self.latest_raw_frame is not None:
                return self.latest_raw_frame.copy()
            return None

    def wait_for_jpeg(self, last_seq, timeout=0.5):
        """Blocks until a newer pre-encoded JPEG frame is ready or timeout expires."""
        with self.frame_condition:
            if self.latest_jpeg_seq == last_seq:
                self.frame_condition.wait(timeout=timeout)
            if self.latest_jpeg_bytes is not None and self.latest_jpeg_seq != last_seq:
                return self.latest_jpeg_bytes, self.latest_jpeg_seq
            return None, last_seq

    def get_latest_actions(self):
        """Thread-safe getter for the latest AI posture and action metadata"""
        with self.frame_lock:
            return dict(self.latest_actions)

    def mask_url(self, url):
        return re.sub(r'(rtsp://)([^:@/]+):([^@/]+)@', r'\1***:***@', url or "")

    def _encode_stream_jpeg(self, frame):
        """Downscales high-res frames to max 960px wide for fast, low-bandwidth MJPEG delivery."""
        h, w = frame.shape[:2]
        if w > 960:
            scale = 960.0 / float(w)
            stream_img = cv2.resize(frame, (960, max(1, int(h * scale))), interpolation=cv2.INTER_AREA)
        else:
            stream_img = frame
        ok, buf = cv2.imencode('.jpg', stream_img, [cv2.IMWRITE_JPEG_QUALITY, 68])
        return buf.tobytes() if ok else None

    def _rtsp_reader_loop(self):
        """Continuously drains RTSP frames so the OpenCV/FFmpeg buffer never falls behind live."""
        consecutive_fail_reads = 0
        while self.is_running and self.reader_alive and self.cap and self.cap.isOpened():
            ret, frame = self.cap.read()
            if not ret or frame is None or frame.size == 0:
                consecutive_fail_reads += 1
                if consecutive_fail_reads > 35:
                    logger.warning(f"[{self.camera_name}] Lost video frames from RTSP stream.")
                    break
                time.sleep(0.01)
                continue

            consecutive_fail_reads = 0
            with self.cap_condition:
                self.captured_frame = frame
                self.captured_seq += 1
                self.cap_condition.notify_all()

        self.reader_alive = False
        with self.cap_condition:
            self.cap_condition.notify_all()

    def _inference_loop(self):
        """Runs YOLO pose estimation + temporal fall tracking asynchronously off the streaming path."""
        last_ai_seq = -1
        state_priority = {
            "FALL_CONFIRMED": 4,
            "FALL_IN_PROGRESS": 3,
            "FALL_SUSPECTED": 2,
            "RECOVERY": 1,
            "NORMAL": 0,
        }

        while self.is_running and self.reader_alive:
            frame = None
            with self.cap_condition:
                if self.captured_seq == last_ai_seq:
                    self.cap_condition.wait(timeout=0.25)
                if self.captured_frame is not None and self.captured_seq != last_ai_seq:
                    frame = self.captured_frame
                    last_ai_seq = self.captured_seq

            if frame is None:
                continue

            persons = self.pose_detector.detect(frame)
            tracks = self.temporal_tracker.update(persons)

            is_alert = False
            primary_posture = "Person standing" if persons else "Monitoring (Area Clear)"
            primary_hand = "None"
            highest_state = "NORMAL"
            highest_prio = -1

            for track in tracks:
                prio = state_priority.get(track.state, 0)
                if prio > highest_prio:
                    highest_prio = prio
                    highest_state = track.state
                    primary_posture = track.movement_label
                if track.hand_gesture != "None" and primary_hand == "None":
                    primary_hand = track.hand_gesture
                if track.state == "FALL_CONFIRMED":
                    is_alert = True
                    if track.can_trigger_alert() and self.active_incident_context is None:
                        track.mark_alert_dispatched()
                        self._trigger_fall_incident(frame, track)

            with self.ai_lock:
                self.ai_persons = persons
                self.ai_tracks = tracks
                self.ai_is_alert = is_alert
                self.ai_primary_posture = primary_posture
                self.ai_primary_hand = primary_hand
                self.ai_highest_state = highest_state

    def run(self):
        reconnect_delay = 3.0
        logger.info(f"[{self.camera_name}] Worker started for camera ID {self.cam_id}")

        while self.is_running:
            try:
                connected = self._connect_rtsp()
                if not connected:
                    self._update_backend_status("DISCONNECTED", "Failed to connect to RTSP stream.")
                    time.sleep(reconnect_delay)
                    reconnect_delay = min(reconnect_delay * 1.5, MAX_RECONNECT_DELAY_SECONDS)
                    continue

                reconnect_delay = 3.0
                hls_stream_url = self.hls_segmenter.get_stream_url(LOCAL_IP)
                threading.Thread(
                    target=self._update_backend_status,
                    args=("CONNECTED", None, hls_stream_url),
                    daemon=True,
                ).start()

                self.reader_alive = True
                reader_thread = threading.Thread(target=self._rtsp_reader_loop, daemon=True)
                ai_thread = threading.Thread(target=self._inference_loop, daemon=True)
                reader_thread.start()
                ai_thread.start()

                last_render_seq = -1

                while self.is_running and self.reader_alive:
                    frame = None
                    with self.cap_condition:
                        if self.captured_seq == last_render_seq:
                            self.cap_condition.wait(timeout=0.3)
                        if self.captured_frame is not None and self.captured_seq != last_render_seq:
                            frame = self.captured_frame
                            last_render_seq = self.captured_seq

                    if frame is None:
                        continue

                    # 1. Pre-roll & post-roll incident buffers (keep raw frames)
                    self.pre_roll_buffer.append(frame)
                    if self.active_incident_context is not None:
                        self.post_roll_queue.append(frame)
                        if len(self.post_roll_queue) >= (self.fps * POST_ROLL_RECORD_SECONDS):
                            self._finalize_incident_video()

                    # 2. Read latest decoupled AI detections without blocking video frames
                    with self.ai_lock:
                        persons = self.ai_persons
                        tracks = self.ai_tracks
                        is_alert = self.ai_is_alert
                        primary_posture = self.ai_primary_posture
                        primary_hand = self.ai_primary_hand
                        highest_state = self.ai_highest_state

                    # 3. Render skeletons, bounding boxes & HUD banner over live frame
                    time_str = time.strftime("%H:%M:%S")
                    if is_alert:
                        status_banner = f"ALERT: FALL DETECTED! | {self.camera_name.upper()} ({self.room_name}) | {time_str}"
                    else:
                        status_banner = f"{self.camera_name.upper()} · {self.room_name.upper()} | Posture: {primary_posture} | Hand: {primary_hand} | {time_str}"

                    annotated_frame = self.pose_detector.draw_overlays(
                        frame, persons, tracks_map=tracks, status_banner=status_banner, is_alert=is_alert
                    )

                    jpeg_bytes = self._encode_stream_jpeg(annotated_frame)

                    # 4. Publish live frame + pre-encoded JPEG to waiting MJPEG clients immediately
                    with self.frame_condition:
                        self.latest_raw_frame = frame
                        self.latest_annotated_frame = annotated_frame
                        if jpeg_bytes is not None:
                            self.latest_jpeg_bytes = jpeg_bytes
                            self.latest_jpeg_seq += 1
                        self.latest_actions = {
                            "posture": primary_posture,
                            "hand_gesture": primary_hand,
                            "fall_state": highest_state,
                            "persons_count": len(persons),
                            "timestamp": time.strftime("%Y-%m-%d %H:%M:%S")
                        }
                        self.frame_condition.notify_all()

                    # 5. Periodic heartbeat to backend (non-blocking)
                    if (time.time() - self.last_heartbeat_time) > 8.0:
                        self.last_heartbeat_time = time.time()
                        mjpeg_stream_url = f"http://{LOCAL_IP}:{STREAM_PORT}/mjpeg/camera_{self.cam_id}"
                        threading.Thread(
                            target=self._update_backend_status,
                            args=("CONNECTED", None, mjpeg_stream_url),
                            daemon=True,
                        ).start()

                self.reader_alive = False
                reader_thread.join(timeout=1.5)
                ai_thread.join(timeout=1.5)

            except Exception as e:
                logger.error(f"[{self.camera_name}] Error in stream worker loop: {e}", exc_info=True)
                self._update_backend_status("ERROR", str(e))
                time.sleep(reconnect_delay)
            finally:
                self.reader_alive = False
                self._release_cap()

        logger.info(f"[{self.camera_name}] Worker stopped.")

    def _connect_rtsp(self):
        """Attempts to open RTSP stream via OpenCV with TCP transport, supporting dual stream fallback"""
        self._release_cap()
        masked = self.mask_url(self.raw_rtsp_url)
        logger.info(f"[{self.camera_name}] Connecting to RTSP stream: {masked}")

        # Quick TCP socket check to prevent 30s ffmpeg hanging if camera IP is offline
        import socket
        try:
            m = re.match(r'^rtsp://(?:[^:@/]+:[^@/]+@)?([^:/]+)(?::(\d+))?', self.raw_rtsp_url)
            if m:
                host = m.group(1)
                port = int(m.group(2)) if m.group(2) else 554
                s = socket.create_connection((host, port), timeout=2.0)
                s.close()
        except Exception as e:
            logger.warning(f"[{self.camera_name}] Camera unreachable via TCP: {e}")
            return False

        os.environ["OPENCV_FFMPEG_CAPTURE_OPTIONS"] = (
            "rtsp_transport;tcp|fflags;nobuffer|flags;low_delay|framedrop|stimeout;4000000|max_delay;0|reorder_queue_size;0"
        )

        # Candidate streams: primary requested, followed by fallback stream (/stream1 <-> /stream2)
        urls_to_try = [self.raw_rtsp_url]
        if "/stream1" in self.raw_rtsp_url:
            urls_to_try.append(self.raw_rtsp_url.replace("/stream1", "/stream2"))
        elif "/stream2" in self.raw_rtsp_url:
            urls_to_try.append(self.raw_rtsp_url.replace("/stream2", "/stream1"))

        for url in urls_to_try:
            try:
                self.cap = cv2.VideoCapture(url, cv2.CAP_FFMPEG)
                if not self.cap.isOpened():
                    self._release_cap()
                    continue
                self.cap.set(cv2.CAP_PROP_BUFFERSIZE, 1)

                # Verify consecutive live frame receipt
                frames_got = 0
                for _ in range(5):
                    ret, frame = self.cap.read()
                    if ret and frame is not None and frame.size > 0:
                        frames_got += 1
                        if frames_got >= 2:
                            h, w = frame.shape[:2]
                            self.resolution = f"{w}x{h}"
                            raw_fps = self.cap.get(cv2.CAP_PROP_FPS)
                            self.fps = int(raw_fps) if (raw_fps and 0 < raw_fps < 120) else 15
                            self.pre_roll_buffer = deque(maxlen=self.fps * PRE_ROLL_BUFFER_SECONDS)
                            logger.info(f"[{self.camera_name}] Connected ({url.split('/')[-1]}): {self.resolution} @ {self.fps} fps")
                            return True
                    time.sleep(0.04)

                self._release_cap()
            except Exception as e:
                logger.warning(f"[{self.camera_name}] Failed opening {self.mask_url(url)}: {e}")
                self._release_cap()

        logger.warning(f"[{self.camera_name}] Unable to acquire valid video frames from camera streams.")
        return False

    def _release_cap(self):
        if self.cap is not None:
            try:
                self.cap.release()
            except Exception:
                pass
            self.cap = None

    def _update_backend_status(self, status, error_msg=None, hls_url=None):
        """Posts camera heartbeat and connection status to PHP backend"""
        payload = {
            "camera_id": int(self.cam_id),
            "email": self.user_email,
            "connection_status": status,
            "last_error": error_msg or "",
            "fps": self.fps,
            "resolution": self.resolution,
        }
        if hls_url:
            payload["hls_stream_url"] = hls_url

        headers = {
            "Content-Type": "application/json",
            "X-Service-Key": SERVICE_SECRET_KEY
        }

        for base in BACKEND_BASE_URLS:
            try:
                url = f"{base}/cctv/update_status.php"
                resp = requests.post(url, json=payload, headers=headers, timeout=5)
                if resp.status_code == 200:
                    return
            except Exception:
                continue

    def _generate_incident_id(self):
        timestamp = time.strftime("%Y%m%d-%H%M%S")
        rand_suffix = f"{int(time.time() * 1000) % 10000:04d}"
        return f"INC-{timestamp}-{rand_suffix}"

    def _trigger_fall_incident(self, frame, track):
        """Captures evidence snapshot and begins post-roll recording"""
        incident_id = self._generate_incident_id()
        logger.warning(f"[{self.camera_name}] >>> REAL FALL CONFIRMED! Incident ID: {incident_id} <<<")

        # Save snapshot
        snapshot_filename = f"IMG_{incident_id}_{int(time.time())}.jpg"
        snapshot_path = os.path.join(EVIDENCE_DIR, snapshot_filename)
        cv2.imwrite(snapshot_path, frame)

        # Context for post-roll recording
        self.active_incident_context = {
            "incident_id": incident_id,
            "snapshot_path": snapshot_path,
            "snapshot_filename": snapshot_filename,
            "pre_roll_frames": list(self.pre_roll_buffer),
            "confidence": track.fall_confidence,
            "trigger_time": time.strftime("%Y-%m-%d %H:%M:%S")
        }
        self.post_roll_queue = []

    def _finalize_incident_video(self):
        """Encodes pre-roll + post-roll frames into an MP4 video and uploads evidence"""
        ctx = self.active_incident_context
        self.active_incident_context = None

        if not ctx:
            return

        incident_id = ctx["incident_id"]
        pre_frames = ctx["pre_roll_frames"]
        post_frames = self.post_roll_queue
        self.post_roll_queue = []

        all_frames = pre_frames + post_frames
        if not all_frames:
            return

        video_filename = f"fall_{incident_id}_{int(time.time())}.mp4"
        video_path = os.path.join(EVIDENCE_DIR, video_filename)

        h, w = all_frames[0].shape[:2]
        fourcc = cv2.VideoWriter_fourcc(*'mp4v')
        out = cv2.VideoWriter(video_path, fourcc, self.fps, (w, h))
        for f in all_frames:
            out.write(f)
        out.release()

        logger.info(f"[{self.camera_name}] Saved incident video: {video_path} ({len(all_frames)} frames)")

        # Dispatch evidence upload & incident creation in background thread
        threading.Thread(target=self._dispatch_to_backend, args=(ctx, video_path), daemon=True).start()

    def _dispatch_to_backend(self, ctx, video_path):
        """Uploads snapshot and video to PHP backend and calls fall_action.php"""
        incident_id = ctx["incident_id"]
        snapshot_path = ctx["snapshot_path"]
        conf_pct = int(ctx["confidence"] * 100)
        event_time = ctx["trigger_time"]

        photo_url = ""
        video_url = ""

        # 1. Upload photo evidence
        for base in BACKEND_BASE_URLS:
            try:
                upload_endpoint = f"{base}/fall/upload_evidence.php"
                with open(snapshot_path, "rb") as f:
                    files = {"file": (os.path.basename(snapshot_path), f, "image/jpeg")}
                    data = {"email": self.user_email, "incident_id": incident_id, "media_type": "photo"}
                    resp = requests.post(upload_endpoint, files=files, data=data, timeout=15)
                    if resp.status_code == 200 and resp.json().get("success"):
                        photo_url = resp.json().get("relative_url", "")
                        break
            except Exception as e:
                logger.warning(f"Photo upload to {base} failed: {e}")

        # 2. Upload video evidence
        for base in BACKEND_BASE_URLS:
            try:
                upload_endpoint = f"{base}/fall/upload_evidence.php"
                with open(video_path, "rb") as f:
                    files = {"file": (os.path.basename(video_path), f, "video/mp4")}
                    data = {"email": self.user_email, "incident_id": incident_id, "media_type": "video"}
                    resp = requests.post(upload_endpoint, files=files, data=data, timeout=30)
                    if resp.status_code == 200 and resp.json().get("success"):
                        video_url = resp.json().get("relative_url", "")
                        break
            except Exception as e:
                logger.warning(f"Video upload to {base} failed: {e}")

        # 3. Create fall record in MySQL via fall_action.php
        fall_payload = {
            "action": "add",
            "email": self.user_email,
            "incident_id": incident_id,
            "person_name": f"Person in {self.room_name}",
            "event_time": event_time,
            "location": self.room_name,
            "status": "Emergency",
            "details": f"CCTV Fall Detection on {self.camera_name} ({conf_pct}% confidence). Immediate caregiver assistance recommended.",
            "photo_url": photo_url,
            "video_url": video_url,
            "detection_result": f"Confirmed Fall ({conf_pct}%)",
            "notification_status": "DISPATCHED",
            "source_type": "CCTV_CAMERA",
            "camera_id": int(self.cam_id),
            "is_red_dot": 1
        }

        for base in BACKEND_BASE_URLS:
            try:
                action_endpoint = f"{base}/fall/fall_action.php"
                resp = requests.post(action_endpoint, json=fall_payload, timeout=10)
                if resp.status_code == 200 and resp.json().get("success"):
                    logger.info(f"[{self.camera_name}] Successfully created fall record in backend: {incident_id}")
                    break
            except Exception as e:
                logger.error(f"Failed to post fall action to {base}: {e}")

    def stop(self):
        self.is_running = False
        self._release_cap()
        HlsServer.remove_segmenter(self.cam_id)
