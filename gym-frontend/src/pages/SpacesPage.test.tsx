import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import SpacesPage from './SpacesPage';
import { createSpace, getSpaces, setSpaceStatus, updateSpace } from '../services/spaceService';
import type { GymSpace } from '../types';

vi.mock('../services/spaceService');

const ACTIVE: GymSpace = { id: 1, name: 'Sala 1', active: true };
const INACTIVE: GymSpace = { id: 2, name: 'Depósito', active: false };

function renderPage() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <SpacesPage />
    </QueryClientProvider>,
  );
}

beforeEach(() => {
  vi.mocked(getSpaces).mockResolvedValue([ACTIVE, INACTIVE]);
  vi.mocked(createSpace).mockResolvedValue({ id: 3, name: 'Exterior', active: true });
  vi.mocked(updateSpace).mockResolvedValue(ACTIVE);
  vi.mocked(setSpaceStatus).mockResolvedValue(ACTIVE);
});

// Spec 0006: página de espacios del ADMIN.
describe('SpacesPage (spec 0006)', () => {
  it('AC-0006-18: cargar un nombre y confirmar llama a createSpace con ese nombre', async () => {
    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: /Nuevo espacio/i }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByRole('textbox'), 'Exterior');
    await user.click(within(dialog).getByRole('button', { name: /Crear espacio/i }));

    expect(createSpace).toHaveBeenCalledWith('Exterior');
  });

  it('AC-0006-18: en un espacio activo, dar de baja (con confirmación) llama a setSpaceStatus(id, false)', async () => {
    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: 'Dar de baja Sala 1' }));
    expect(setSpaceStatus).not.toHaveBeenCalled();
    const dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Dar de baja' }));

    expect(setSpaceStatus).toHaveBeenCalledWith(1, false);
  });

  it('AC-0006-18: en un espacio inactivo, reactivar llama a setSpaceStatus(id, true)', async () => {
    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: 'Reactivar Depósito' }));

    expect(setSpaceStatus).toHaveBeenCalledWith(2, true);
    expect(screen.queryByRole('button', { name: 'Reactivar Sala 1' })).not.toBeInTheDocument();
  });

  it('AC-0006-18: renombrar llama a updateSpace con el id y el nombre nuevo', async () => {
    const user = userEvent.setup();
    renderPage();

    await user.click(await screen.findByRole('button', { name: 'Renombrar Sala 1' }));
    const dialog = await screen.findByRole('dialog');
    const input = within(dialog).getByRole('textbox');
    await user.clear(input);
    await user.type(input, 'Sala Grande');
    await user.click(within(dialog).getByRole('button', { name: /Guardar/i }));

    expect(updateSpace).toHaveBeenCalledWith(1, 'Sala Grande');
  });

  it('muestra el estado vacío cuando no hay espacios', async () => {
    vi.mocked(getSpaces).mockResolvedValue([]);
    renderPage();

    expect(await screen.findByText('Todavía no hay espacios')).toBeInTheDocument();
  });

  it('muestra el estado de error si no se pueden cargar', async () => {
    vi.mocked(getSpaces).mockRejectedValue(new Error('Network Error'));
    renderPage();

    expect(await screen.findByText('No pudimos cargar los espacios')).toBeInTheDocument();
  });
});
