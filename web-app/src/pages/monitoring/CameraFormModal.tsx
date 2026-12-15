import { useState, type FormEvent } from 'react'
import { AlertBanner, Button, Dialog, Input, PasswordInput, Select } from '../../components'
import { cctvService, type NormalizedCctvCamera } from '../../services'
import type { TestCameraResponse } from '../../types/backend.types'
import { getApiErrorMessage } from '../../utils'

export interface CameraFormModalProps {
  open: boolean
  email: string
  editingCamera: NormalizedCctvCamera | null
  onClose: () => void
  onSaved: () => Promise<void> | void
}

const STREAM_PATH_OPTIONS = [
  { value: 'stream1', label: '/stream1 (HD Main Stream)' },
  { value: 'stream2', label: '/stream2 (Sub Stream · Lower Bandwidth)' },
  { value: 'h264Preview_01_main', label: '/h264Preview_01_main (Reolink)' },
  { value: 'live/ch0', label: '/live/ch0 (Generic RTSP)' },
]

export function CameraFormModal({
  open,
  email,
  editingCamera,
  onClose,
  onSaved,
}: CameraFormModalProps) {
  if (!open) return null
  return (
    <CameraFormModalInner
      email={email}
      editingCamera={editingCamera}
      onClose={onClose}
      onSaved={onSaved}
    />
  )
}

function CameraFormModalInner({
  email,
  editingCamera,
  onClose,
  onSaved,
}: Omit<CameraFormModalProps, 'open'>) {
  const isEditing = Boolean(editingCamera)

  const [cameraName, setCameraName] = useState(editingCamera?.camera_name ?? '')
  const [roomName, setRoomName] = useState(editingCamera?.room_name ?? 'Living Room')
  const [description, setDescription] = useState(editingCamera?.description ?? '')
  const [ipAddress, setIpAddress] = useState(editingCamera?.ip_address ?? '')
  const [port, setPort] = useState(String(editingCamera?.port || 554))
  const [username, setUsername] = useState(editingCamera?.username ?? '')
  const [password, setPassword] = useState(editingCamera?.password ?? '')
  const [streamPath, setStreamPath] = useState('stream1')
  const [rtspUrl, setRtspUrl] = useState(editingCamera?.rtsp_url ?? '')
  const [isSaving, setIsSaving] = useState(false)
  const [isTesting, setIsTesting] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [testResult, setTestResult] = useState<TestCameraResponse | null>(null)

  const parsedPort = Number(port) > 0 ? Number(port) : 554

  const handleTest = async () => {
    if (isTesting || isSaving) return
    if (!ipAddress.trim() && !rtspUrl.trim()) {
      setFormError('Enter an IP address or full RTSP URL to test connectivity.')
      return
    }
    setFormError(null)
    setTestResult(null)
    setIsTesting(true)

    try {
      const result = await cctvService.testConnection({
        email,
        camera_id: editingCamera ? Number(editingCamera.id) : undefined,
        ip_address: ipAddress.trim(),
        port: parsedPort,
        username: username.trim(),
        password,
        stream_path: streamPath,
        rtsp_url: rtspUrl.trim(),
      })
      setTestResult(result)
    } catch (err) {
      setFormError(getApiErrorMessage(err, 'Camera connection test failed.'))
    } finally {
      setIsTesting(false)
    }
  }

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault()
    if (isSaving) return

    if (!cameraName.trim()) {
      setFormError('Camera name is required.')
      return
    }
    if (!ipAddress.trim() && !rtspUrl.trim()) {
      setFormError('Provide either a camera IP address or a complete RTSP URL.')
      return
    }

    setFormError(null)
    setIsSaving(true)

    try {
      if (editingCamera) {
        await cctvService.updateCamera({
          id: Number(editingCamera.id),
          email,
          camera_name: cameraName.trim(),
          room_name: roomName.trim() || 'Living Room',
          description: description.trim(),
          ip_address: ipAddress.trim(),
          port: parsedPort,
          username: username.trim(),
          password,
          stream_path: streamPath,
          rtsp_url: rtspUrl.trim(),
          stream_type: 'RTSP',
        })
      } else {
        await cctvService.addCamera({
          email,
          camera_name: cameraName.trim(),
          room_name: roomName.trim() || 'Living Room',
          description: description.trim(),
          ip_address: ipAddress.trim(),
          port: parsedPort,
          username: username.trim(),
          password,
          stream_path: streamPath,
          rtsp_url: rtspUrl.trim(),
          stream_type: 'RTSP',
        })
      }
      await onSaved()
      onClose()
    } catch (err) {
      setFormError(getApiErrorMessage(err, 'Unable to save camera settings.'))
    } finally {
      setIsSaving(false)
    }
  }

  return (
    <Dialog
      open
      onClose={onClose}
      title={isEditing ? 'Edit CCTV Camera' : 'Add CCTV Camera'}
      subtitle="Connect an RTSP camera station (such as Tapo C200 or ONVIF IP camera) to your MySQL care workspace."
      size="md"
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        {formError && <AlertBanner variant="error" message={formError} />}

        {testResult && (
          <AlertBanner
            variant={testResult.success ? 'success' : 'warning'}
            title={`Test result: ${testResult.connection_status || (testResult.success ? 'CONNECTED' : 'ERROR')}`}
            message={
              <div className="space-y-1">
                <div>{testResult.message}</div>
                {testResult.hint && <div className="text-[11px] opacity-90">{testResult.hint}</div>}
                {testResult.fps || testResult.resolution ? (
                  <div className="font-mono text-[11px]">
                    Stream: {testResult.resolution || '—'} @ {testResult.fps ?? '—'} fps
                  </div>
                ) : null}
              </div>
            }
          />
        )}

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Input
            label="Camera name"
            placeholder="Tapo Living Room"
            value={cameraName}
            onChange={(e) => setCameraName(e.target.value)}
            disabled={isSaving}
            required
          />
          <Input
            label="Room location"
            placeholder="Living Room"
            value={roomName}
            onChange={(e) => setRoomName(e.target.value)}
            disabled={isSaving}
          />
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
          <div className="sm:col-span-2">
            <Input
              label="Camera IP address"
              placeholder="192.168.1.50"
              value={ipAddress}
              onChange={(e) => setIpAddress(e.target.value)}
              disabled={isSaving}
            />
          </div>
          <Input
            label="RTSP port"
            type="number"
            min={1}
            max={65535}
            value={port}
            onChange={(e) => setPort(e.target.value)}
            disabled={isSaving}
          />
        </div>

        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <Input
            label="Camera account username"
            placeholder="Camera RTSP username"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            disabled={isSaving}
          />
          <PasswordInput
            label="Camera account password"
            placeholder="Camera RTSP password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            disabled={isSaving}
          />
        </div>

        <Select
          label="Stream path"
          value={streamPath}
          onChange={(e) => setStreamPath(e.target.value)}
          options={STREAM_PATH_OPTIONS}
          disabled={isSaving}
        />

        <Input
          label="Full RTSP URL (optional override)"
          placeholder="rtsp://user:pass@192.168.1.50:554/stream1"
          helperText="Leave blank to compose automatically from IP, port, credentials, and stream path."
          value={rtspUrl}
          onChange={(e) => setRtspUrl(e.target.value)}
          disabled={isSaving}
        />

        <Input
          label="Description / notes"
          placeholder="Mounted above living room doorway"
          value={description}
          onChange={(e) => setDescription(e.target.value)}
          disabled={isSaving}
        />

        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-[#E2ECF6] pt-3">
          <Button
            type="button"
            variant="outline"
            isLoading={isTesting}
            disabled={isSaving}
            onClick={() => void handleTest()}
          >
            Test Connection
          </Button>

          <div className="flex items-center gap-2">
            <Button type="button" variant="outline" onClick={onClose} disabled={isSaving}>
              Cancel
            </Button>
            <Button type="submit" isLoading={isSaving}>
              {isEditing ? 'Save Changes' : 'Register Camera'}
            </Button>
          </div>
        </div>
      </form>
    </Dialog>
  )
}

