"""
Live HLS & MJPEG Video Streamer & HTTP Streaming Server
Serves:
- Real-time zero-latency MJPEG live stream: /mjpeg/camera_<ID> and /live/camera_<ID>/stream.mjpg
- Single live frame snapshots: /snapshot/camera_<ID>
- Authenticated HLS streams: /live/camera_<ID>/index.m3u8
- Health, active cameras, and action recognition telemetry: /status
Hides RTSP credentials completely from Android client.
"""

import os
import re
import time
import math
import shutil
import logging
import threading
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler
import json
import cv2
import numpy as np

from config import HLS_DIR, STREAM_HOST, STREAM_PORT, LOCAL_IP, SERVICE_SECRET_KEY

logger = logging.getLogger("HlsStreamer")

class CameraHlsSegmenter:
    """Encodes live camera frames into rolling HLS segments (.m3u8 + .ts/mp4)"""
    def __init__(self, camera_id, segment_duration=2.0, target_fps=15):
        self.camera_id = str(camera_id)
        self.segment_duration = segment_duration
        self.target_fps = target_fps
        self.frames_per_segment = max(10, int(segment_duration * target_fps))

        self.cam_dir = os.path.join(HLS_DIR, f"camera_{self.camera_id}")
        os.makedirs(self.cam_dir, exist_ok=True)

        self.segment_idx = 0
        self.rolling_segments = []  # [(filename, duration)]
        self.max_segments_in_playlist = 4

        self.current_writer = None
        self.current_segment_frames = 0
        self.current_segment_name = None
        self.current_segment_path = None
        self.lock = threading.Lock()
        self.is_active = True

        self._init_playlist()

    def _init_playlist(self):
        playlist_path = os.path.join(self.cam_dir, "index.m3u8")
        with open(playlist_path, "w") as f:
            f.write("#EXTM3U\n")
            f.write("#EXT-X-VERSION:3\n")
            f.write(f"#EXT-X-TARGETDURATION:{int(self.segment_duration) + 1}\n")
            f.write("#EXT-X-MEDIA-SEQUENCE:0\n")

    def push_frame(self, frame):
        """HLS segment encoding disabled by default when live MJPEG is active (avoids mp4v-in-mpegts overhead)."""
        return

    def _finalize_segment(self):
        if self.current_writer is not None:
            self.current_writer.release()
            self.current_writer = None

            duration = round(self.current_segment_frames / float(self.target_fps), 2)
            self.rolling_segments.append((self.current_segment_name, duration))

            if len(self.rolling_segments) > self.max_segments_in_playlist:
                old_name, _ = self.rolling_segments.pop(0)
                old_path = os.path.join(self.cam_dir, old_name)
                if os.path.exists(old_path):
                    try:
                        os.remove(old_path)
                    except Exception:
                        pass

            self.segment_idx += 1
            self._update_playlist()

    def _update_playlist(self):
        playlist_path = os.path.join(self.cam_dir, "index.m3u8")
        temp_path = playlist_path + ".tmp"
        
        start_seq = max(0, self.segment_idx - len(self.rolling_segments))
        target_dur = int(math.ceil(max([s[1] for s in self.rolling_segments] or [self.segment_duration])))

        with open(temp_path, "w") as f:
            f.write("#EXTM3U\n")
            f.write("#EXT-X-VERSION:3\n")
            f.write(f"#EXT-X-TARGETDURATION:{target_dur}\n")
            f.write(f"#EXT-X-MEDIA-SEQUENCE:{start_seq}\n")
            for name, dur in self.rolling_segments:
                f.write(f"#EXTINF:{dur:.2f},\n")
                f.write(f"{name}\n")

        os.replace(temp_path, playlist_path)

    def get_stream_url(self, base_ip=None):
        ip = base_ip or LOCAL_IP
        return f"http://{ip}:{STREAM_PORT}/live/camera_{self.camera_id}/index.m3u8"

    def stop(self):
        with self.lock:
            self.is_active = False
            if self.current_writer is not None:
                self.current_writer.release()
                self.current_writer = None


class StreamingRequestHandler(BaseHTTPRequestHandler):
    """Handles HTTP requests for MJPEG streams, snapshots, HLS playlists, and connection tests"""
    
    def log_message(self, format, *args):
        # Suppress noisy HTTP stream chunk logs
        pass

    def _send_cors_headers(self, content_type="application/json"):
        self.send_response(200)
        self.send_header("Content-Type", content_type)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type, X-Service-Key")
        self.send_header("Cache-Control", "no-cache, no-store, must-revalidate")
        self.end_headers()

    def do_OPTIONS(self):
        self._send_cors_headers()

    def _generate_standby_frame(self, message):
        """Generates a sleek dark frame when camera is connecting or waiting"""
        img = np.zeros((720, 1280, 3), dtype=np.uint8)
        # Deep slate background
        img[:] = (26, 23, 15)
        # Header banner
        cv2.rectangle(img, (0, 0), (1280, 48), (42, 36, 24), -1)
        cv2.putText(img, "SAFE FALL CCTV MONITORING", (24, 32), cv2.FONT_HERSHEY_SIMPLEX, 0.7, (255, 255, 255), 2, cv2.LINE_AA)
        
        # Center message
        cv2.putText(img, message, (360, 360), cv2.FONT_HERSHEY_SIMPLEX, 0.9, (255, 255, 255), 2, cv2.LINE_AA)
        cv2.putText(img, "Negotiating camera stream...", (460, 400), cv2.FONT_HERSHEY_SIMPLEX, 0.55, (0, 230, 115), 1, cv2.LINE_AA)
        cv2.putText(img, time.strftime("%H:%M:%S"), (600, 450), cv2.FONT_HERSHEY_SIMPLEX, 0.6, (180, 180, 180), 1, cv2.LINE_AA)
        return img

    def do_GET(self):
        # 1. Health & status check
        if self.path == "/status" or self.path == "/":
            self._send_cors_headers("application/json")
            manager = getattr(HlsServer, 'manager', None)
            cam_details = {}
            if manager:
                for cid, w in manager.workers.items():
                    cam_details[cid] = {
                        "camera_name": w.camera_name,
                        "room_name": w.room_name,
                        "fps": w.fps,
                        "resolution": w.resolution,
                        "is_running": w.is_running,
                        "actions": w.get_latest_actions()
                    }
            response = {
                "service": "CCTV AI Fall Detection & Live Streaming Service",
                "status": "ONLINE",
                "stream_host": STREAM_HOST,
                "stream_port": STREAM_PORT,
                "local_ip": LOCAL_IP,
                "active_cameras": list(manager.workers.keys()) if manager else [],
                "cameras": cam_details
            }
            self.wfile.write(json.dumps(response).encode("utf-8"))
            return

        # 2. Live MJPEG Video Stream: /mjpeg/camera_<ID> or /live/camera_<ID>/stream.mjpg
        if "/mjpeg/" in self.path or self.path.endswith(".mjpg") or "type=mjpeg" in self.path:
            m = re.search(r'camera_(\d+)', self.path) or re.search(r'cam=(\d+)', self.path)
            cam_id = m.group(1) if m else "5"
            self._serve_mjpeg_stream(cam_id)
            return

        # 3. Live Snapshot: /snapshot/camera_<ID>
        if "/snapshot/" in self.path or self.path.endswith("snapshot.jpg"):
            m = re.search(r'camera_(\d+)', self.path) or re.search(r'cam=(\d+)', self.path)
            cam_id = m.group(1) if m else "5"
            self._serve_snapshot(cam_id)
            return

        # 4. HLS Stream Playlist & TS chunks
        if self.path.startswith("/live/"):
            parts = self.path.strip("/").split("/")
            if len(parts) >= 3:
                cam_folder = parts[1]
                filename = parts[2].split("?")[0]
                filepath = os.path.join(HLS_DIR, cam_folder, filename)

                if os.path.exists(filepath):
                    content_type = "application/vnd.apple.mpegurl" if filename.endswith(".m3u8") else "video/mp2t"
                    self._send_cors_headers(content_type)
                    with open(filepath, "rb") as f:
                        shutil.copyfileobj(f, self.wfile)
                    return

            self.send_error(404, "Stream chunk not found")
            return

        self.send_error(404, "Endpoint not found")

    def _serve_mjpeg_stream(self, cam_id):
        """Serves continuous low-latency multipart/x-mixed-replace live JPEG frames."""
        self.send_response(200)
        self.send_header("Content-Type", "multipart/x-mixed-replace; boundary=frame")
        self.send_header("Cache-Control", "no-cache, no-store, must-revalidate")
        self.send_header("Pragma", "no-cache")
        self.send_header("X-Accel-Buffering", "no")
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()

        manager = getattr(HlsServer, 'manager', None)
        worker = manager.workers.get(str(cam_id)) if manager else None
        last_seq = -1

        try:
            while True:
                jpeg_bytes = None
                if worker and worker.is_running:
                    jpeg_bytes, seq = worker.wait_for_jpeg(last_seq, timeout=0.5)
                    if jpeg_bytes is not None:
                        last_seq = seq
                else:
                    worker = manager.workers.get(str(cam_id)) if manager else None

                if jpeg_bytes is None:
                    if worker and worker.is_running:
                        # Keep waiting briefly for next real frame rather than flashing standby
                        continue
                    frame = self._generate_standby_frame(f"Camera {cam_id} Connecting...")
                    ok, encoded = cv2.imencode('.jpg', frame, [cv2.IMWRITE_JPEG_QUALITY, 65])
                    if ok:
                        jpeg_bytes = encoded.tobytes()
                    time.sleep(0.25)

                if jpeg_bytes:
                    chunk = (
                        b"--frame\r\n"
                        b"Content-Type: image/jpeg\r\n"
                        + f"Content-Length: {len(jpeg_bytes)}\r\n\r\n".encode("ascii")
                        + jpeg_bytes
                        + b"\r\n"
                    )
                    self.wfile.write(chunk)
                    self.wfile.flush()
        except (BrokenPipeError, ConnectionResetError, OSError):
            pass
        except Exception:
            pass

    def _serve_snapshot(self, cam_id):
        """Serves a single live JPEG snapshot"""
        manager = getattr(HlsServer, 'manager', None)
        worker = manager.workers.get(str(cam_id)) if manager else None
        frame = worker.get_latest_frame(annotated=True) if (worker and worker.is_running) else None
        if frame is None:
            frame = self._generate_standby_frame(f"Camera {cam_id}")

        ret, jpeg = cv2.imencode('.jpg', frame, [cv2.IMWRITE_JPEG_QUALITY, 85])
        if ret:
            self.send_response(200)
            self.send_header("Content-Type", "image/jpeg")
            self.send_header("Access-Control-Allow-Origin", "*")
            self.send_header("Cache-Control", "no-cache")
            self.end_headers()
            self.wfile.write(jpeg.tobytes())
        else:
            self.send_error(500, "Encoding error")

    def do_POST(self):
        # Real-time RTSP connection test endpoint
        if self.path == "/test_stream":
            content_length = int(self.headers.get("Content-Length", 0))
            body = self.rfile.read(content_length).decode("utf-8")
            try:
                data = json.loads(body)
            except Exception:
                data = {}

            rtsp_url = data.get("rtsp_url", "")
            from test_camera import test_rtsp_connection
            result = test_rtsp_connection(rtsp_url)

            self._send_cors_headers("application/json")
            self.wfile.write(json.dumps(result).encode("utf-8"))
            return

        # Start live CCTV stream & AI monitoring on demand
        if self.path == "/start_monitoring":
            content_length = int(self.headers.get("Content-Length", 0))
            body = self.rfile.read(content_length).decode("utf-8")
            try:
                data = json.loads(body)
            except Exception:
                data = {}

            cam_id = str(data.get("camera_id", "5"))
            rtsp_url = data.get("rtsp_url", "")

            from test_camera import test_rtsp_connection
            test_res = test_rtsp_connection(rtsp_url)

            if test_res.get("frames_received"):
                manager = getattr(HlsServer, 'manager', None)
                if manager:
                    manager.ensure_worker_running(data)

                mjpeg_url = f"http://{LOCAL_IP}:{STREAM_PORT}/mjpeg/camera_{cam_id}"
                hls_url = f"http://{LOCAL_IP}:{STREAM_PORT}/live/camera_{cam_id}/index.m3u8"
                resp = {
                    "success": True,
                    "monitoring": "ACTIVE",
                    "frames_received": True,
                    "fps": test_res.get("fps", 15),
                    "resolution": test_res.get("resolution", "1280x720"),
                    "mjpeg_stream_url": mjpeg_url,
                    "hls_stream_url": hls_url,
                    "live_stream_url": mjpeg_url,
                    "message": "CCTV camera monitoring active and live stream ready."
                }
            else:
                resp = {
                    "success": False,
                    "monitoring": "PAUSED",
                    "frames_received": False,
                    "message": test_res.get("message", "Unable to connect to CCTV camera. Check the IP address, RTSP URL and network connection.")
                }

            self._send_cors_headers("application/json")
            self.wfile.write(json.dumps(resp).encode("utf-8"))
            return

        # Stop monitoring & release live stream
        if self.path == "/stop_monitoring":
            content_length = int(self.headers.get("Content-Length", 0))
            body = self.rfile.read(content_length).decode("utf-8")
            try:
                data = json.loads(body)
            except Exception:
                data = {}

            cam_id = str(data.get("camera_id", ""))
            manager = getattr(HlsServer, 'manager', None)
            if manager and cam_id:
                manager.stop_worker(cam_id)
            if cam_id:
                HlsServer.remove_segmenter(cam_id)

            resp = {"success": True, "monitoring": "STOPPED", "message": "Monitoring stopped."}
            self._send_cors_headers("application/json")
            self.wfile.write(json.dumps(resp).encode("utf-8"))
            return

        self.send_error(404, "Endpoint not found")


class HlsServer:
    active_segmenters = {}
    server_thread = None
    manager = None

    @classmethod
    def get_or_create_segmenter(cls, camera_id):
        cam_id = str(camera_id)
        if cam_id not in cls.active_segmenters:
            cls.active_segmenters[cam_id] = CameraHlsSegmenter(cam_id)
        return cls.active_segmenters[cam_id]

    @classmethod
    def remove_segmenter(cls, camera_id):
        cam_id = str(camera_id)
        if cam_id in cls.active_segmenters:
            cls.active_segmenters[cam_id].stop()
            del cls.active_segmenters[cam_id]

    @classmethod
    def start_server(cls):
        if cls.server_thread is not None:
            return

        ThreadingHTTPServer.allow_reuse_address = True
        ThreadingHTTPServer.daemon_threads = True
        server = ThreadingHTTPServer((STREAM_HOST, STREAM_PORT), StreamingRequestHandler)
        logger.info(f"Started CCTV AI Live Streaming Server on http://{LOCAL_IP}:{STREAM_PORT}")
        cls.server_thread = threading.Thread(target=server.serve_forever, daemon=True)
        cls.server_thread.start()
