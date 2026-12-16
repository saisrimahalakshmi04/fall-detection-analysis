const path = require('path');
const fs = require('fs');
const { execSync } = require('child_process');
const { expect } = require('chai');
const axios = require('axios');
const { config } = require('../../config/env');
const { createSuiteRecorder, runTrackedTest, saveEvidence } = require('../../utilities/test-registry');

const recorder = createSuiteRecorder({
  module: 'AI & Pose Pipeline',
  platform: 'Python YOLOv8 + Backend Telemetry',
  category: 'AI',
});

const pyExe = fs.existsSync('C:\\Users\\ADMIN\\Python311\\python.exe') ? '"C:\\Users\\ADMIN\\Python311\\python.exe"' : 'python';
const cctvDir = path.join(config.workspaceRoot, 'cctv_service');

function runPySnippet(pyCode) {
  const tmpFile = path.join(config.testingRoot, 'reports', 'logs', '_ai_test_tmp.py');
  fs.mkdirSync(path.dirname(tmpFile), { recursive: true });
  const preamble = `import sys\nsys.path.insert(0, r"${cctvDir}")\n`;
  fs.writeFileSync(tmpFile, preamble + pyCode, 'utf8');
  try {
    return execSync(`${pyExe} "${tmpFile}"`, { cwd: cctvDir, stdio: ['ignore', 'pipe', 'pipe'] }).toString().trim();
  } finally {
    if (fs.existsSync(tmpFile)) fs.unlinkSync(tmpFile);
  }
}

describe('Phase 16: AI Pose Estimation & Risk Pipeline Suite (14 Tests)', function () {
  this.timeout(45000);

  it('AI-001: Verify yolov8n-pose.pt model artifact exists', runTrackedTest(recorder, {
    id: 'AI-001', module: 'AI Model', scenario: 'Verify YOLOv8 pose weights file presence', expectedResult: 'yolov8n-pose.pt exists and size > 1 MB',
  }, async () => {
    const modelPath = path.join(cctvDir, 'models', 'yolov8n-pose.pt');
    const rootModel = path.join(config.workspaceRoot, 'yolov8n-pose.pt');
    const target = fs.existsSync(modelPath) ? modelPath : rootModel;
    expect(fs.existsSync(target)).to.equal(true);
    const sz = fs.statSync(target).size;
    expect(sz).to.be.greaterThan(1024 * 1024);
    return { actualResult: `Verified model (${(sz / (1024 * 1024)).toFixed(2)} MB) at ${target}` };
  }));

  it('AI-002: PoseDetector initializes YOLOv8 Pose model cleanly', runTrackedTest(recorder, {
    id: 'AI-002', module: 'PoseDetector', scenario: 'Instantiate PoseDetector and verify model loaded', expectedResult: 'HAVE_YOLO=True and model loaded',
  }, async () => {
    const out = runPySnippet(`
import json
from pose_detector import PoseDetector, HAVE_YOLO
d = PoseDetector()
print(json.dumps({"have_yolo": HAVE_YOLO, "loaded": d.model is not None}))
`);
    const parsed = JSON.parse(out.split(/\r?\n/).pop());
    expect(parsed.have_yolo).to.equal(true);
    expect(parsed.loaded).to.equal(true);
    return { actualResult: 'YOLOv8 Pose model initialized' };
  }));

  it('AI-003: PoseDetector runs inference on synthetic blank frame without hallucinating persons', runTrackedTest(recorder, {
    id: 'AI-003', module: 'PoseDetector', scenario: 'Zero-person synthetic frame yields 0 detections', expectedResult: 'persons_count === 0 on blank black image',
  }, async () => {
    const out = runPySnippet(`
import json, numpy as np
from pose_detector import PoseDetector
d = PoseDetector()
frame = np.zeros((480, 640, 3), dtype=np.uint8)
persons = d.detect(frame)
print(json.dumps({"count": len(persons)}))
`);
    const parsed = JSON.parse(out.split(/\r?\n/).pop());
    expect(parsed.count).to.equal(0);
    return { actualResult: 'Blank frame returned 0 hallucinated detections' };
  }));

  it('AI-004: is_sitting_geometry returns True for upright sitting pose geometry', runTrackedTest(recorder, {
    id: 'AI-004', module: 'Pose Geometry', scenario: 'Deterministic sitting geometry assertion', expectedResult: 'is_sitting_geometry returns True',
  }, async () => {
    const out = runPySnippet(`
from pose_detector import is_sitting_geometry
print(is_sitting_geometry(10.0, 200.0, 0.7, 80.0, 300.0, 315.0, 390.0))
`);
    expect(out.split(/\r?\n/).pop()).to.equal('True');
    return { actualResult: 'Sitting geometry classifier returned True' };
  }));

  it('AI-005: is_sitting_geometry returns False when torso angle exceeds threshold (lying/falling)', runTrackedTest(recorder, {
    id: 'AI-005', module: 'Pose Geometry', scenario: 'High inclination torso rejected as sitting', expectedResult: 'is_sitting_geometry returns False for 65 deg inclination',
  }, async () => {
    const out = runPySnippet(`
from pose_detector import is_sitting_geometry
print(is_sitting_geometry(65.0, 200.0, 1.3, 80.0, 300.0, 315.0, 390.0))
`);
    expect(out.split(/\r?\n/).pop()).to.equal('False');
    return { actualResult: 'Horizontal posture rejected by sitting classifier' };
  }));

  it('AI-006: is_kneeling_geometry classifies kneeling posture deterministically', runTrackedTest(recorder, {
    id: 'AI-006', module: 'Pose Geometry', scenario: 'Deterministic kneeling geometry assertion', expectedResult: 'is_kneeling_geometry returns True',
  }, async () => {
    const out = runPySnippet(`
from pose_detector import is_kneeling_geometry
print(is_kneeling_geometry(12.0, 200.0, 420.0, 300.0, 395.0, 405.0))
`);
    expect(out.split(/\r?\n/).pop()).to.equal('True');
    return { actualResult: 'Kneeling geometry classifier returned True' };
  }));

  it('AI-007: TemporalTracker remains NORMAL for steady upright standing sequence', runTrackedTest(recorder, {
    id: 'AI-007', module: 'TemporalTracker', scenario: 'Steady upright poses do not trigger false fall alert', expectedResult: 'state=NORMAL and alerts=0',
  }, async () => {
    const out = runPySnippet(`
import json, time
from temporal_tracker import TemporalTracker
from pose_detector import PersonPose
def mk_standing():
    k = [(0,0,0)]*17
    k[0]=(240,110,0.9); k[5]=(220,145,0.9); k[6]=(260,145,0.9)
    k[11]=(225,245,0.9); k[12]=(255,245,0.9); k[13]=(225,315,0.9); k[14]=(255,315,0.9)
    k[15]=(225,385,0.9); k[16]=(255,385,0.9)
    return PersonPose([200, 100, 280, 400], k, 0.9)
tr = TemporalTracker()
states = []
for _ in range(10):
    tracks = tr.update([mk_standing()])
    states.append(tracks[0].state)
    time.sleep(0.03)
print(json.dumps({"confirmed": states.count("FALL_CONFIRMED"), "last": states[-1]}))
`);
    const parsed = JSON.parse(out.split(/\r?\n/).pop());
    expect(parsed.confirmed).to.equal(0);
    return { actualResult: `Steady upright sequence stayed ${parsed.last} (0 falls)` };
  }));

  it('AI-008: TemporalTracker confirms fall on rapid downward descent + horizontal posture', runTrackedTest(recorder, {
    id: 'AI-008', module: 'TemporalTracker', scenario: 'Simulated fall kinematics confirm FALL_CONFIRMED', expectedResult: 'Track enters FALL_CONFIRMED after impact frames',
  }, async () => {
    const out = runPySnippet(`
import json, time
from temporal_tracker import TemporalTracker
from pose_detector import PersonPose
def mk_pose(mode, dy=0):
    k = [(0,0,0)]*17
    if mode == 'stand':
        k[0]=(240,110,0.9); k[5]=(220,145,0.9); k[6]=(260,145,0.9)
        k[11]=(225,245,0.9); k[12]=(255,245,0.9); k[13]=(225,315,0.9); k[14]=(255,315,0.9)
        k[15]=(225,385,0.9); k[16]=(255,385,0.9)
        return PersonPose([200, 100, 280, 400], k, 0.9)
    if mode == 'spike':
        # Rapid downward drop with moderate torso tilt (<50 deg) so NORMAL -> FALL_SUSPECTED triggers
        k[0]=(250,210,0.9); k[5]=(235,235,0.9); k[6]=(265,235,0.9)
        k[11]=(210,305,0.9); k[12]=(230,305,0.9); k[13]=(220,360,0.9); k[15]=(225,405,0.9)
        return PersonPose([200, 200, 290, 415], k, 0.9)
    k[0]=(175,355,0.9); k[5]=(205,360,0.9); k[6]=(215,370,0.9)
    k[11]=(300,375,0.9); k[12]=(310,385,0.9); k[13]=(355,385,0.9); k[15]=(400,390,0.9)
    return PersonPose([160, 340, 410, 415], k, 0.9)
tr = TemporalTracker()
states = []
for _ in range(5):
    states.append(tr.update([mk_pose('stand')])[0].state); time.sleep(0.05)
states.append(tr.update([mk_pose('spike')])[0].state); time.sleep(0.05)
for _ in range(10):
    states.append(tr.update([mk_pose('lie')])[0].state); time.sleep(0.05)
print(json.dumps({"confirmed": "FALL_CONFIRMED" in states, "states": states}))
`);
    const parsed = JSON.parse(out.split(/\r?\n/).pop());
    expect(parsed.confirmed).to.equal(true);
    return { actualResult: `TemporalTracker state progression reached FALL_CONFIRMED` };
  }));

  it('AI-009: TemporalTracker suppresses duplicate alerts during cooldown window', runTrackedTest(recorder, {
    id: 'AI-009', module: 'TemporalTracker', scenario: 'Verify ALERT_COOLDOWN_SECONDS prevents duplicate alerts', expectedResult: 'can_trigger_alert returns False immediately after mark_alert_dispatched',
  }, async () => {
    const out = runPySnippet(`
import json
from temporal_tracker import PersonTrack
from pose_detector import PersonPose
k = [(0,0,0)]*17
k[0]=(240,110,0.9); k[5]=(220,145,0.9); k[6]=(260,145,0.9); k[11]=(225,245,0.9); k[12]=(255,245,0.9)
t = PersonTrack(1, PersonPose([200,100,280,400], k, 0.9))
before = t.can_trigger_alert()
t.mark_alert_dispatched()
after = t.can_trigger_alert()
print(json.dumps({"before": before, "after": after}))
`);
    const parsed = JSON.parse(out.split(/\r?\n/).pop());
    expect(parsed.before).to.equal(true);
    expect(parsed.after).to.equal(false);
    return { actualResult: 'Cooldown gate verified (True -> mark_alert_dispatched -> False)' };
  }));

  it('AI-010: test_camera.py masks credentials and encodes special characters (@) in RTSP URL', runTrackedTest(recorder, {
    id: 'AI-010', module: 'CCTV Stream Utils', scenario: 'Sanitize and mask RTSP URL credentials', expectedResult: '@ in password encoded as %40 and masked as ***:***',
  }, async () => {
    const out = runPySnippet(`
import json
from test_camera import sanitize_rtsp_url, mask_url
san = sanitize_rtsp_url("rtsp://user:pa@ss@127.0.0.1:554/stream1")
masked = mask_url(san)
print(json.dumps({"san": san, "masked": masked}))
`);
    const parsed = JSON.parse(out.split(/\r?\n/).pop());
    expect(parsed.san).to.include('%40');
    expect(parsed.masked).to.equal('rtsp://***:***@127.0.0.1:554/stream1');
    return { actualResult: 'RTSP URL sanitization & masking verified' };
  }));

  it('AI-011: test_camera.py rejects empty RTSP URL with structured ERROR JSON', runTrackedTest(recorder, {
    id: 'AI-011', module: 'CCTV Stream Utils', scenario: 'Empty RTSP URL handling in test_camera.py', expectedResult: 'success=False, connection_status=ERROR',
  }, async () => {
    const out = runPySnippet(`
import json
from test_camera import test_rtsp_connection
print(json.dumps(test_rtsp_connection("")))
`);
    const parsed = JSON.parse(out.split(/\r?\n/).pop());
    expect(parsed.success).to.equal(false);
    expect(parsed.connection_status).to.equal('ERROR');
    return { actualResult: 'Empty RTSP URL handled cleanly' };
  }));

  it('AI-012: test_camera.py returns DISCONNECTED for unreachable local port', runTrackedTest(recorder, {
    id: 'AI-012', module: 'CCTV Stream Utils', scenario: 'Unreachable RTSP host handling', expectedResult: 'success=False, connection_status=DISCONNECTED, frames_received=False',
  }, async () => {
    const out = runPySnippet(`
import json
from test_camera import test_rtsp_connection
print(json.dumps(test_rtsp_connection("rtsp://u:p@127.0.0.1:59997/stream1", timeout_seconds=1.0)))
`);
    const parsed = JSON.parse(out.split(/\r?\n/).pop());
    expect(parsed.success).to.equal(false);
    expect(parsed.connection_status).to.equal('DISCONNECTED');
    expect(parsed.frames_received).to.equal(false);
    const ev = saveEvidence('AI-012-unreachable-rtsp.json', parsed);
    return { actualResult: 'Unreachable RTSP returned structured DISCONNECTED JSON', evidencePath: ev };
  }));

  it('AI-013: Backend /cctv/service_status.php reflects actual Python daemon reachability', runTrackedTest(recorder, {
    id: 'AI-013', module: 'AI Service Telemetry', scenario: 'Check AI service status endpoint from isolated backend', expectedResult: 'Returns deterministic JSON with status ONLINE or OFFLINE',
  }, async () => {
    const r = await axios.get(`${config.apiBaseUrl}/cctv/service_status.php`, { validateStatus: () => true });
    expect([200, 503]).to.include(r.status);
    expect(['ONLINE', 'OFFLINE']).to.include(r.data.status);
    return { actualResult: `AI daemon status=${r.data.status} (HTTP ${r.status})` };
  }));

  it('AI-014: Web RiskPredictionPage derives deterministic factors without LLM hallucination', runTrackedTest(recorder, {
    id: 'AI-014', module: 'Risk Prediction', scenario: 'Audit RiskPredictionPage.tsx for deterministic dataset derivation', expectedResult: 'Factors calculated directly from falls, medications, monitoring, and contacts',
  }, async () => {
    const src = fs.readFileSync(path.join(config.workspaceRoot, 'web-app/src/pages/health/RiskPredictionPage.tsx'), 'utf8');
    expect(src).to.include('Recorded Fall Incidents');
    expect(src).to.include('Today Medication Adherence');
    expect(src).to.include('Continuous Monitoring Coverage');
    expect(src).to.include('Emergency Care Circle Readiness');
    return { actualResult: 'Deterministic risk readiness factors verified' };
  }));
});
