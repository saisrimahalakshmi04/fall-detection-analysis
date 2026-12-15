import { BrowserRouter } from 'react-router-dom'
import { ToastViewport } from './components'
import { AppRoutes } from './routes'
import { AuthProvider, ToastProvider } from './store'

export function App() {
  return (
    <BrowserRouter>
      <ToastProvider>
        <AuthProvider>
          <AppRoutes />
          <ToastViewport />
        </AuthProvider>
      </ToastProvider>
    </BrowserRouter>
  )
}

export default App
