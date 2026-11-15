import axios from 'axios';
import { toast } from 'react-toastify';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8080/api',
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// Un id fijo por tipo de aviso: si una pantalla dispara varios requests que fallan, se ve un solo toast.
const AVISOS = {
  servidor: { id: 'api-error-servidor', texto: 'Ocurrió un error en el servidor. Intentá más tarde.' },
  sesion: { id: 'api-error-sesion', texto: 'Tu sesión expiró. Iniciá sesión de nuevo.' },
  red: { id: 'api-error-red', texto: 'No se pudo conectar con el servidor. Revisá tu conexión.' },
} as const;

function avisar(aviso: (typeof AVISOS)[keyof typeof AVISOS]) {
  toast.error(aviso.texto, { toastId: aviso.id });
}

api.interceptors.response.use(
  (response) => {
    return response;
  },
  (error) => {
    if (error.response) {
      const status = error.response.status;
      // Un 401 del login es "credenciales incorrectas", no una sesión vencida: lo muestra LoginPage.
      const esLogin = typeof error.config?.url === 'string' && error.config.url.includes('/auth/login');
      if (status >= 500) {
        avisar(AVISOS.servidor);
      } else if (status === 401 && !esLogin) {
        avisar(AVISOS.sesion);
      }

      if (status === 404 && !error.response.data?.message) {
         console.error("Endpoint no encontrado");
      }
    } else if (error.request) {
      avisar(AVISOS.red);
    }

    return Promise.reject(error);
  }
);

export default api;
