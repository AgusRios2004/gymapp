import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import StaffPage from './StaffPage';
import { getProfessors, deleteProfessor } from '../services/professorService';
import type { Professor } from '../types';

vi.mock('../services/professorService');
vi.mock('react-toastify', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

const HUGO: Professor = {
  id: 9,
  name: 'Hugo',
  lastName: 'Ibarra',
  dni: '91111222',
  phone: '1188990011',
  email: 'hugo@gym.test',
  active: true,
};

function renderStaffPage() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <StaffPage />
    </QueryClientProvider>,
  );
}

// Spec 0017 (DES-15): dar de baja a un profesor confirma con ConfirmModal, no con window.confirm.
describe('StaffPage - baja de un profesor con ConfirmModal (spec 0017)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getProfessors).mockResolvedValue([HUGO]);
    vi.mocked(deleteProfessor).mockResolvedValue(undefined);
  });

  it('AC-0017-12: el botón de baja abre "¿Dar de baja a Hugo?"; confirmar llama a deleteProfessor con el id', async () => {
    const confirmSpy = vi.spyOn(window, 'confirm');
    const user = userEvent.setup();
    renderStaffPage();

    await user.click(await screen.findByRole('button', { name: 'Dar de baja a Hugo' }));

    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('¿Dar de baja a Hugo?')).toBeInTheDocument();
    expect(deleteProfessor).not.toHaveBeenCalled();

    await user.click(within(dialog).getByRole('button', { name: 'Confirmar' }));

    await vi.waitFor(() => expect(deleteProfessor).toHaveBeenCalled());
    expect(vi.mocked(deleteProfessor).mock.calls[0][0]).toBe(9);
    expect(confirmSpy).not.toHaveBeenCalled();
  });

  it('AC-0017-12: cancelar no llama a deleteProfessor', async () => {
    const user = userEvent.setup();
    renderStaffPage();

    await user.click(await screen.findByRole('button', { name: 'Dar de baja a Hugo' }));
    await user.click(within(await screen.findByRole('dialog')).getByRole('button', { name: 'Cancelar' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(deleteProfessor).not.toHaveBeenCalled();
  });

  it('AC-0017-12: un profesor inactivo pregunta "¿Reactivar a Hugo?"', async () => {
    vi.mocked(getProfessors).mockResolvedValue([{ ...HUGO, active: false }]);
    const user = userEvent.setup();
    renderStaffPage();

    await user.click(await screen.findByRole('button', { name: 'Reactivar a Hugo' }));

    expect(within(await screen.findByRole('dialog')).getByText('¿Reactivar a Hugo?')).toBeInTheDocument();
  });
});
