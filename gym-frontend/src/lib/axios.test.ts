import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { AxiosAdapter, InternalAxiosRequestConfig } from 'axios';
import { AxiosError } from 'axios';

vi.mock('react-toastify', () => ({
  toast: { error: vi.fn(), success: vi.fn() },
}));

import { toast } from 'react-toastify';
import api from './axios';

/** Adapter que responde con el status dado, o sin respuesta si status es null (red caída). */
function adapterCon(status: number | null): AxiosAdapter {
  return (config: InternalAxiosRequestConfig) => {
    if (status === null) {
      return Promise.reject(new AxiosError('Network Error', 'ERR_NETWORK', config, {}));
    }
    const response = { data: {}, status, statusText: '', headers: {}, config };
    return Promise.reject(
      new AxiosError(`status ${status}`, 'ERR_BAD_RESPONSE', config, {}, response),
    );
  };
}

describe('interceptor de lib/axios (spec 0016)', () => {
  let alertSpy: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    vi.clearAllMocks();
    alertSpy = vi.spyOn(window, 'alert').mockImplementation(() => {});
  });

  afterEach(() => {
    alertSpy.mockRestore();
  });

  it('AC-0016-09: un 500 avisa con un toast de error, no llama a alert y rechaza; cuatro 500 comparten el toastId', async () => {
    const pedidos = [1, 2, 3, 4].map(() => api.get('/clients', { adapter: adapterCon(500) }));
    const resultados = await Promise.allSettled(pedidos);

    expect(resultados.every((r) => r.status === 'rejected')).toBe(true);
    expect(alertSpy).not.toHaveBeenCalled();
    expect(toast.error).toHaveBeenCalledTimes(4);
    const llamadas = vi.mocked(toast.error).mock.calls;
    for (const [texto, opciones] of llamadas) {
      expect(texto).toBe('Ocurrió un error en el servidor. Intentá más tarde.');
      expect(opciones).toEqual({ toastId: llamadas[0][1] && (llamadas[0][1] as { toastId: string }).toastId });
    }
    const ids = new Set(llamadas.map(([, o]) => (o as { toastId: string }).toastId));
    expect(ids.size).toBe(1);
    expect([...ids][0]).toBeTruthy();
  });

  it('AC-0016-10: un 401 fuera del login avisa que la sesión expiró, sin alert', async () => {
    await expect(api.get('/clients', { adapter: adapterCon(401) })).rejects.toBeDefined();

    expect(alertSpy).not.toHaveBeenCalled();
    expect(toast.error).toHaveBeenCalledTimes(1);
    expect(vi.mocked(toast.error).mock.calls[0][0]).toBe('Tu sesión expiró. Iniciá sesión de nuevo.');
  });

  it('AC-0016-11: un 401 de POST /auth/login no muestra toast ni alert y se rechaza con status 401', async () => {
    await expect(
      api.post('/auth/login', {}, { adapter: adapterCon(401) }),
    ).rejects.toMatchObject({ response: { status: 401 } });

    expect(toast.error).not.toHaveBeenCalled();
    expect(alertSpy).not.toHaveBeenCalled();
  });

  it('AC-0016-12: un request sin respuesta avisa que no hay conexión, sin alert', async () => {
    await expect(api.get('/clients', { adapter: adapterCon(null) })).rejects.toBeDefined();

    expect(alertSpy).not.toHaveBeenCalled();
    expect(toast.error).toHaveBeenCalledTimes(1);
    expect(vi.mocked(toast.error).mock.calls[0][0]).toBe(
      'No se pudo conectar con el servidor. Revisá tu conexión.',
    );
  });

  it('los tres avisos usan identificadores distintos', async () => {
    await Promise.allSettled([
      api.get('/a', { adapter: adapterCon(500) }),
      api.get('/b', { adapter: adapterCon(401) }),
      api.get('/c', { adapter: adapterCon(null) }),
    ]);
    const ids = vi.mocked(toast.error).mock.calls.map(([, o]) => (o as { toastId: string }).toastId);
    expect(new Set(ids).size).toBe(3);
  });
});
