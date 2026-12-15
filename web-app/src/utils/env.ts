export const ENV = {
  APP_NAME: import.meta.env.VITE_APP_NAME || 'Safe Fall',
  API_BASE_URL: import.meta.env.VITE_API_BASE_URL || '/api',
  BACKEND_TARGET: import.meta.env.VITE_BACKEND_TARGET || 'http://localhost/fall_backend',
  CCTV_SERVICE_TARGET: import.meta.env.VITE_CCTV_SERVICE_TARGET || 'http://127.0.0.1:8080',
} as const

