import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { describe, expect, it, vi } from 'vitest';
import MonthlyTypesPage from './MonthlyTypesPage';
import { getMonthlyTypes, deleteMonthlyType } from '../services/monthlyTypeService';

vi.mock('../services/monthlyTypeService');

// Spec 0009: el precio del plan salía con toLocaleString() sin locale ($20,000 en inglés).
describe('MonthlyTypesPage - precio del plan en formato argentino (spec 0009)', () => {
  it('AC-0009-06: un plan de 20000 muestra $20.000 en su tarjeta', async () => {
    vi.mocked(getMonthlyTypes).mockResolvedValue([{ id: 4, type: 'Plan Full', price: 20000, durationDays: 30 }]);
    render(
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MonthlyTypesPage />
      </QueryClientProvider>,
    );

    await screen.findByText('Plan Full');
    expect(screen.getByText('$20.000')).toBeInTheDocument();
  });
});

// Spec 0017 (DES-15): borrar un plan confirma con ConfirmModal.
describe('MonthlyTypesPage - borrar un plan con ConfirmModal (spec 0017)', () => {
  it('AC-0017-11: borrar abre un diálogo con el nombre del plan; cancelar no borra y confirmar llama a deleteMonthlyType con el id', async () => {
    vi.mocked(getMonthlyTypes).mockResolvedValue([{ id: 4, type: 'Plan Full', price: 20000, durationDays: 30 }]);
    vi.mocked(deleteMonthlyType).mockResolvedValue(undefined);
    const confirmSpy = vi.spyOn(window, 'confirm');
    const user = userEvent.setup();
    render(
      <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
        <MonthlyTypesPage />
      </QueryClientProvider>,
    );

    await user.click(await screen.findByRole('button', { name: 'Eliminar Plan Full' }));
    let dialog = await screen.findByRole('dialog');
    expect(dialog).toHaveTextContent('Plan Full');

    await user.click(within(dialog).getByRole('button', { name: 'Cancelar' }));
    expect(deleteMonthlyType).not.toHaveBeenCalled();

    await user.click(screen.getByRole('button', { name: 'Eliminar Plan Full' }));
    dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Confirmar' }));

    await vi.waitFor(() => expect(deleteMonthlyType).toHaveBeenCalled());
    expect(vi.mocked(deleteMonthlyType).mock.calls[0][0]).toBe(4);
    expect(confirmSpy).not.toHaveBeenCalled();
  });
});
