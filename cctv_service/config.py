"""
Configuration for CCTV AI Fall Detection & Live Video Streaming Service
"""

import os
import socket

# Backend HTTP endpoints
BACKEND_BASE_URLS = [
    os.getenv("BACKEND_URL", "http://localhost/fall_backend"),
    "http://127.0.0.1/fall_backend",
    "http://10.0.2.2/fall_backend",
]

SERVICE_SECRET_KEY = os.getenv("SERVICE_SECRET_KEY", "fall_cctv_ai_service_key")

# Streaming server configuration
STREAM_HOST = "0.0.0.0"
STREAM_PORT = int(os.getenv("STREAM_PORT", "8080"))

# Path for temporary HLS chunks and incident evidence
BASE_DIR = os.path.dirname(os.path.abspath(__file__))
HLS_DIR = os.path.join(BASE_DIR, "hls_streams")
EVIDENCE_DIR = os.path.join(BASE_DIR, "evidence")
MODELS_DIR = os.path.join(BASE_DIR, "models")

for d in [HLS_DIR, EVIDENCE_DIR, MODELS_DIR]:
    os.makedirs(d, exist_ok=True)

# AI Pose & Fall Detection Parameters
YOLO_MODEL_NAME = os.getenv("YOLO_MODEL", "yolov8n-pose.pt")
INFERENCE_DEVICE = os.getenv("INFERENCE_DEVICE", "cpu")  # 'cpu' or 'cuda:0'
POSE_CONFIDENCE_THRESHOLD = 0.40

# Temporal Fall Detection Logic Parameters
# Frame rate assumed ~15-25 fps; window of 20-30 frames (~1.0 - 1.5 seconds)
TEMPORAL_WINDOW_FRAMES = 25
FALL_DESCENT_VELOCITY_THRESHOLD = 0.035  # Normalized downward movement per frame
HORIZONTAL_ASPECT_RATIO_THRESHOLD = 1.08 # Bounding box width/height > 1.08 when fallen
BODY_INCLINATION_ANGLE_THRESHOLD = 50.0  # Degrees from vertical axis (>50° = horizontal/lying)
POST_IMPACT_INACTIVITY_FRAMES = 4        # Consecutive frames of horizontal posture to confirm fall
ALERT_COOLDOWN_SECONDS = 15              # Minimum seconds between duplicate alerts for same camera

# Pre-roll & Post-roll recording settings
PRE_ROLL_BUFFER_SECONDS = 6
POST_ROLL_RECORD_SECONDS = 5
MAX_RECONNECT_DELAY_SECONDS = 30

def get_local_ip():
    """Detect local LAN IP for providing streaming URLs to Android devices"""
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("8.8.8.8", 80))
        ip = s.getsockname()[0]
        s.close()
        return ip
    except Exception:
        return "127.0.0.1"

LOCAL_IP = get_local_ip()
