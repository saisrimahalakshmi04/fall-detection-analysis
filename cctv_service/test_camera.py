"""
Standalone Utility to Test RTSP Camera Connections & Verify Video Frames
Only reports CONNECTED when actual live video frames are received.
Supports TP-Link Tapo C200 and standard ONVIF / RTSP IP cameras.
Supports dual-stream fallback: /stream1 (1080p) and /stream2 (360p).
"""

import sys
import os
import re
import json
import time
import socket
import urllib.parse

def mask_url(url):
    """Safely mask username:password in RTSP URLs for logs and user feedback"""
    if not url:
        return ""
    return re.sub(r'(rtsp://)([^:@/]+):([^@/]+)@', r'\1***:***@', url)

def parse_rtsp_host_port(rtsp_url):
    """Extract host and port from an RTSP URL"""
    try:
        m = re.match(r'^rtsp://(?:[^:@/]+:[^@/]+@)?([^:/]+)(?::(\d+))?', rtsp_url)
        if m:
            host = m.group(1)
            port = int(m.group(2)) if m.group(2) else 554
            return host, port
    except Exception:
        pass
    return None, 554

def sanitize_rtsp_url(url):
    """Sanitize and encode username & password with special characters like @ in passwords"""
    if not url:
        return ""
    m = re.match(r'^(rtsp://)([^:]+):(.+)@([^@/]+(?::\d+)?(?:/.*)?)$', url)
    if m:
        prefix, user, pwd, host_part = m.groups()
        # Decode first if already partially encoded to prevent double-encoding
        unquoted_pwd = urllib.parse.unquote(pwd)
        encoded_pwd = urllib.parse.quote(unquoted_pwd, safe='')
        unquoted_user = urllib.parse.unquote(user)
        encoded_user = urllib.parse.quote(unquoted_user, safe='')
        return f"{prefix}{encoded_user}:{encoded_pwd}@{host_part}"
    return url

def _try_open_stream(rtsp_url, timeout_seconds=5.0):
    """Internal helper to test a single stream URL with OpenCV"""
    try:
        import cv2
    except ImportError:
        return False, 0, "Unknown", "OpenCV (cv2) is not available to test RTSP stream."

    os.environ["OPENCV_FFMPEG_CAPTURE_OPTIONS"] = "rtsp_transport;tcp|stimeout;3000000|max_delay;500000"
    cap = None
    frames_read = 0
    resolution = "Unknown"
    fps = 15

    try:
        cap = cv2.VideoCapture(rtsp_url, cv2.CAP_FFMPEG)
        start_time = time.time()

        if not cap.isOpened():
            return False, 0, resolution, "Tapo camera rejected RTSP connection or credentials invalid."

        while (time.time() - start_time) < timeout_seconds:
            ret, frame = cap.read()
            if ret and frame is not None and frame.size > 0:
                frames_read += 1
                if frames_read >= 2:
                    h, w = frame.shape[:2]
                    resolution = f"{w}x{h}"
                    reported_fps = cap.get(cv2.CAP_PROP_FPS)
                    if reported_fps and 0 < reported_fps < 120:
                        fps = int(reported_fps)
                    break
            else:
                time.sleep(0.04)

        cap.release()
        if frames_read > 0:
            return True, fps, resolution, "Success"
        else:
            return False, 0, resolution, f"Connected to camera, but zero video frames received within {timeout_seconds}s timeout."
    except Exception as e:
        if cap and cap.isOpened():
            cap.release()
        return False, 0, resolution, f"RTSP stream error: {str(e)}"

def test_rtsp_connection(rtsp_url, timeout_seconds=5.0):
    """
    Attempts to open the given RTSP URL using OpenCV and verifies that
    actual video frames are decoded and received.
    Automatically tests secondary stream (/stream2 or /stream1) if primary fails.
    """
    if not rtsp_url:
        return {
            "success": False,
            "connection_status": "ERROR",
            "frames_received": False,
            "message": "RTSP stream URL is empty."
        }

    rtsp_url = sanitize_rtsp_url(rtsp_url)
    masked_url = mask_url(rtsp_url)

    # 1. TCP socket reachability check
    host, port = parse_rtsp_host_port(rtsp_url)
    if host:
        try:
            s = socket.create_connection((host, port), timeout=2.0)
            s.close()
        except (socket.timeout, ConnectionRefusedError, OSError) as e:
            return {
                "success": False,
                "connection_status": "DISCONNECTED",
                "frames_received": False,
                "server_reachable": False,
                "message": f"Camera unreachable at {host}:{port}. Ensure your Tapo camera is powered on and connected to the same Wi-Fi network. ({str(e)})"
            }

    # 2. Test primary stream
    ok, fps, res, err = _try_open_stream(rtsp_url, timeout_seconds)
    if ok:
        stream_path = "stream1" if "/stream1" in rtsp_url else ("stream2" if "/stream2" in rtsp_url else "")
        return {
            "success": True,
            "connection_status": "CONNECTED",
            "frames_received": True,
            "stream_used": stream_path,
            "working_url": rtsp_url,
            "fps": fps,
            "resolution": res,
            "message": f"Live RTSP stream verified ({res} @ {fps} fps). Real video frames received successfully."
        }

    # 3. If primary stream failed, attempt alternate stream path for Tapo C200
    alt_url = None
    if "/stream1" in rtsp_url:
        alt_url = rtsp_url.replace("/stream1", "/stream2")
    elif "/stream2" in rtsp_url:
        alt_url = rtsp_url.replace("/stream2", "/stream1")

    if alt_url:
        alt_ok, alt_fps, alt_res, alt_err = _try_open_stream(alt_url, timeout_seconds)
        if alt_ok:
            alt_stream = "stream2" if "/stream2" in alt_url else "stream1"
            return {
                "success": True,
                "connection_status": "CONNECTED",
                "frames_received": True,
                "stream_used": alt_stream,
                "working_url": alt_url,
                "fps": alt_fps,
                "resolution": alt_res,
                "message": f"Live RTSP stream verified on {alt_stream} ({alt_res} @ {alt_fps} fps). Real video frames received successfully."
            }

    return {
        "success": False,
        "connection_status": "ERROR",
        "frames_received": False,
        "message": f"Unable to retrieve video frames from {masked_url}. {err} Verify your Tapo Camera Account credentials in Tapo App > Settings > Advanced Settings > Camera Account."
    }

if __name__ == "__main__":
    if len(sys.argv) < 2:
        print(json.dumps({
            "success": False,
            "connection_status": "ERROR",
            "frames_received": False,
            "message": "Usage: python test_camera.py <RTSP_URL>"
        }))
        sys.exit(1)

    url = sys.argv[1].strip()
    res = test_rtsp_connection(url)
    print(json.dumps(res))
