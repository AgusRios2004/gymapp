import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import App from './App';

describe('App - rutas públicas (spec 0018)', () => {
  it('AC-0018-08: /register no ofrece alta pública de profesores y lleva al login', async () => {
    localStorage.clear();
    window.history.pushState({}, '', '/register');
    render(<App />);

    expect(await screen.findByRole('button', { name: /Iniciar Sesión/ })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: /Registrarse como Profesor/ })).not.toBeInTheDocument();
    expect(window.location.pathname).toBe('/login');
  });
});
