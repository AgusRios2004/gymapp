import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AxiosError } from 'axios';

vi.mock('react-toastify', () => ({
  toast: { error: vi.fn(), success: vi.fn() },
}));
vi.mock('../services/authService');
vi.mock('../context/AuthContext', () => ({
  useAuth: () => ({ login: vi.fn() }),
}));

import { toast } from 'react-toastify';
import { login as apiLogin } from '../services/authService';
import LoginPage from './LoginPage';

function errorHttp(status: number, data?: unknown) {
  const config = { headers: {} } as never;
  return new AxiosError('fallo', 'ERR', config, {}, {
    status, data, statusText: '', headers: {}, config,
  });
}

async function enviarFormulario() {
  const user = userEvent.setup();
  render(
    <MemoryRouter>
      <LoginPage />
    </MemoryRouter>,
  );
  await user.type(screen.getByPlaceholderText('admin@gym.com'), 'a@b.com');
  await user.type(screen.getByPlaceholderText('••••••••'), 'clave');
  await user.click(screen.getByRole('button', { name: /Iniciar Sesión/ }));
}

describe('LoginPage - errores de login (spec 0016)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.spyOn(console, 'error').mockImplementation(() => {});
  });

  it('AC-0016-13: un 401 muestra un solo toast con el message del backend', async () => {
    vi.mocked(apiLogin).mockRejectedValue(errorHttp(401, { succes: false, message: 'Email o contraseña incorrectos.' }));
    await enviarFormulario();

    await vi.waitFor(() => expect(toast.error).toHaveBeenCalledTimes(1));
    expect(toast.error).toHaveBeenCalledWith('Email o contraseña incorrectos.');
  });

  it('AC-0016-13: un 401 sin message muestra el mismo texto por defecto', async () => {
    vi.mocked(apiLogin).mockRejectedValue(errorHttp(401, {}));
    await enviarFormulario();

    await vi.waitFor(() => expect(toast.error).toHaveBeenCalledTimes(1));
    expect(toast.error).toHaveBeenCalledWith('Email o contraseña incorrectos.');
  });

  it('AC-0016-14: sin respuesta (red caída) no se avisa de contraseña ni de credenciales', async () => {
    vi.mocked(apiLogin).mockRejectedValue(new AxiosError('Network Error', 'ERR_NETWORK'));
    await enviarFormulario();

    await vi.waitFor(() => expect(apiLogin).toHaveBeenCalled());
    await screen.findByRole('button', { name: /Iniciar Sesión/ });
    const textos = vi.mocked(toast.error).mock.calls.map(([t]) => String(t));
    expect(textos.some((t) => /contraseña|credenciales/i.test(t))).toBe(false);
  });

  it('AC-0016-14: un 500 tampoco dice que las credenciales son inválidas', async () => {
    vi.mocked(apiLogin).mockRejectedValue(errorHttp(500, { message: 'Error inesperado, intentá de nuevo.' }));
    await enviarFormulario();

    await vi.waitFor(() => expect(apiLogin).toHaveBeenCalled());
    await screen.findByRole('button', { name: /Iniciar Sesión/ });
    const textos = vi.mocked(toast.error).mock.calls.map(([t]) => String(t));
    expect(textos.some((t) => /contraseña|credenciales/i.test(t))).toBe(false);
  });
});
