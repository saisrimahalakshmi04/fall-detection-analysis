"""
Main CCTV AI Monitoring Service
Orchestrates multi-camera RTSP ingestion, YOLO pose estimation,
fall detection, evidence uploads, and live HLS stream publishing.
"""

import os
import sys
import time
import logging
import signal
import requests

from config import (
    BACKEND_BASE_URLS,
    SERVICE_SECRET_KEY,
    STREAM_PORT,
    LOCAL_IP
)
from pose_detector import PoseDetector
from camera_stream_worker import CameraStreamWorker
from hls_streamer import HlsServer

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] [%(name)s] %(message)s",
    datefmt="%Y-%m-%d %H:%M:%S"
)
logger = logging.getLogger("CctvServiceMain")

class CctvMonitoringManager:
    def __init__(self):
        self.workers = {}  # {cam_id: CameraStreamWorker}
        self.pose_detector = None
        self.is_running = True

    def start(self):
        logger.info("========================================================")
        logger.info("   Starting CCTV AI Real-Time Fall Detection Service     ")
        logger.info(f"   HLS Live Streaming Host: http://{LOCAL_IP}:{STREAM_PORT}")
        logger.info("========================================================")

        # 1. Start embedded HLS / HTTP server
        HlsServer.manager = self
        HlsServer.start_server()

        # 2. Initialize Pose Estimation model
        logger.info("Initializing human pose estimation pipeline...")
        self.pose_detector = PoseDetector()

        # 3. Main discovery loop
        while self.is_running:
            try:
                active_cameras = self._fetch_active_cameras()
                self._reconcile_workers(active_cameras)
            except Exception as e:
                logger.error(f"Error during camera discovery: {e}", exc_info=True)

            # Poll for newly added / edited cameras every 15 seconds
            for _ in range(15):
                if not self.is_running:
                    break
                time.sleep(1.0)

        self._shutdown()

    def _fetch_active_cameras(self):
        """Fetches all active cameras across users from the backend"""
        headers = {
            "X-Service-Key": SERVICE_SECRET_KEY
        }
        
        # Try fetching from backend endpoints
        for base in BACKEND_BASE_URLS:
            try:
                url = f"{base}/cctv/cameras_list.php?for_service=1&email=all"
                resp = requests.get(url, headers=headers, timeout=5)
                if resp.status_code == 200:
                    data = resp.json()
                    cams = data.get("cameras", [])
                    if cams:
                        return cams
            except Exception:
                continue

        # Direct database query fallback if PHP list returned empty or requires specific email
        return self._fetch_cameras_from_db()

    def _fetch_cameras_from_db(self):
        """Direct MySQL read fallback if backend endpoints require user context"""
        try:
            import pymysql
            conn = pymysql.connect(
                host="127.0.0.1",
                port=3306,
                user="root",
                password="",
                database="fall",
                cursorclass=pymysql.cursors.DictCursor,
                connect_timeout=3
            )
            with conn.cursor() as cursor:
                cursor.execute(
                    "SELECT id, user_email, camera_name, room_name, rtsp_url, ip_address, port, username, password, is_active "
                    "FROM cctv_cameras WHERE is_active = 1"
                )
                rows = cursor.fetchall()
            conn.close()
            return rows or []
        except Exception:
            # Also try via PHP CLI helper if pymysql not yet installed
            return self._fetch_cameras_via_php_helper()

    def _fetch_cameras_via_php_helper(self):
        """Executes a quick local PHP command to fetch active camera JSON"""
        try:
            import subprocess
            import json
            php_code = (
                "require 'C:/xampp1/htdocs/fall_backend/config/db_helper.php';"
                "$r = $conn->query('SELECT id, user_email, camera_name, room_name, rtsp_url, ip_address, port, username, password FROM cctv_cameras WHERE is_active = 1');"
                "$rows = []; while($row = $r->fetch_assoc()) { $rows[] = $row; }"
                "echo json_encode($rows);"
            )
            cmd = ["C:\\xampp1\\php\\php.exe", "-r", php_code]
            output = subprocess.check_output(cmd, text=True, timeout=5)
            return json.loads(output) or []
        except Exception:
            return []

    def _reconcile_workers(self, camera_list):
        """Starts workers for newly added cameras, stops removed ones"""
        current_cam_ids = {str(c["id"]) for c in camera_list}

        # 1. Start new cameras
        for cam in camera_list:
            cid = str(cam["id"])
            if cid not in self.workers:
                worker = CameraStreamWorker(cam, self.pose_detector)
                self.workers[cid] = worker
                worker.start()
                logger.info(f"Spawned monitoring thread for camera {cam.get('camera_name')} (ID: {cid})")

        # 2. Stop deleted/deactivated cameras
        dead_ids = [cid for cid in self.workers if cid not in current_cam_ids]
        for cid in dead_ids:
            logger.info(f"Stopping worker for deactivated camera ID {cid}")
            self.workers[cid].stop()
            del self.workers[cid]

    def ensure_worker_running(self, cam_data):
        """Starts worker for a specific camera on demand if not already running"""
        cid = str(cam_data.get("camera_id") or cam_data.get("id", ""))
        if not cid:
            return
        if cid not in self.workers or not self.workers[cid].is_alive():
            cam_info = {
                "id": cid,
                "camera_name": cam_data.get("camera_name", f"Camera {cid}"),
                "room_name": cam_data.get("room_name", "Living room"),
                "user_email": cam_data.get("email", ""),
                "rtsp_url": cam_data.get("rtsp_url", "")
            }
            worker = CameraStreamWorker(cam_info, self.pose_detector)
            self.workers[cid] = worker
            worker.start()
            logger.info(f"On-demand worker started for camera {cam_info['camera_name']} (ID: {cid})")

    def stop_worker(self, cam_id):
        """Stops worker for a specific camera on demand"""
        cid = str(cam_id)
        if cid in self.workers:
            logger.info(f"Stopping worker for camera ID {cid}")
            self.workers[cid].stop()
            del self.workers[cid]

    def _shutdown(self):
        logger.info("Shutting down all camera monitoring workers...")
        for cid, worker in self.workers.items():
            worker.stop()
        self.workers.clear()
        logger.info("All camera workers stopped.")

    def stop(self):
        self.is_running = False


if __name__ == "__main__":
    manager = CctvMonitoringManager()

    def handle_signal(sig, frame):
        logger.info("Interrupt signal received. Stopping service...")
        manager.stop()

    signal.signal(signal.SIGINT, handle_signal)
    signal.signal(signal.SIGTERM, handle_signal)

    manager.start()
