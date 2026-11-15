import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import EditRoutineModal from './EditRoutineModal';
import { getRoutineById, updateRoutine, deleteRoutine } from '../../services/routineService';
import { getExercises, type Exercise } from '../../services/exerciseService';
import type { Routine } from '../../types';

vi.mock('../../services/routineService');
vi.mock('../../services/exerciseService');
vi.mock('react-toastify', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

const EXERCISES: Exercise[] = [
  { id: 11, name: 'Sentadilla', muscleGroup: 'Piernas' },
  { id: 12, name: 'Press banca', muscleGroup: 'Pecho' },
  { id: 13, name: 'Plancha', muscleGroup: 'Core' },
];

const ROUTINE: Routine = {
  id: 5,
  name: 'Fuerza base',
  goal: 'Ganar fuerza',
  active: true,
  days: [
    {
      id: 50,
      dayOrder: 1,
      routineExercises: [{ id: 500, exerciseId: 11, sets: 3, repetitions: 10, weight: 0 }],
    },
  ],
} as unknown as Routine;

function renderModal() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <EditRoutineModal isOpen onClose={vi.fn()} routine={ROUTINE} />
    </QueryClientProvider>,
  );
}

describe('EditRoutineModal - selector de ejercicio con buscador (spec 0017)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getExercises).mockResolvedValue(EXERCISES);
    vi.mocked(getRoutineById).mockResolvedValue(ROUTINE);
    vi.mocked(updateRoutine).mockResolvedValue(ROUTINE);
  });

  it('AC-0017-08: la fila muestra el ejercicio que ya tenía; elegir otro y guardar manda el idExercise nuevo', async () => {
    const user = userEvent.setup();
    renderModal();

    await vi.waitFor(() => expect(screen.getByRole('combobox', { name: 'Ejercicio' })).toHaveValue('Sentadilla'));
    // El modal hace `reset` del formulario al llegar la rutina completa y la lista de ejercicios, y las
    // filas se vuelven a montar: se espera a que se asiente y se vuelve a buscar el combobox.
    await new Promise((resolve) => setTimeout(resolve, 50));
    const combobox = screen.getByRole('combobox', { name: 'Ejercicio' });
    expect(document.body.querySelectorAll('select')).toHaveLength(0);

    await user.click(combobox);
    await user.click(await screen.findByRole('option', { name: 'Press banca' }));
    await user.click(screen.getByRole('button', { name: 'Guardar Cambios' }));

    await vi.waitFor(() => expect(updateRoutine).toHaveBeenCalledTimes(1));
    const payload = vi.mocked(updateRoutine).mock.calls[0][1] as unknown as {
      days: { exercises: { idExercise: number }[] }[];
    };
    expect(vi.mocked(updateRoutine).mock.calls[0][0]).toBe(5);
    expect(payload.days[0].exercises[0].idExercise).toBe(12);
  });

  it('AC-0017-07: una fila agregada sin ejercicio no se guarda y avisa "Debes seleccionar un ejercicio"', async () => {
    const user = userEvent.setup();
    renderModal();
    await vi.waitFor(() => expect(screen.getByRole('combobox', { name: 'Ejercicio' })).toHaveValue('Sentadilla'));

    await user.click(screen.getByRole('button', { name: /AGREGAR/ }));
    await user.click(screen.getByRole('button', { name: 'Guardar Cambios' }));

    expect(await screen.findByText(/Debes seleccionar un ejercicio/)).toBeInTheDocument();
    expect(updateRoutine).not.toHaveBeenCalled();
  });
});

describe('EditRoutineModal - eliminar con ConfirmModal (spec 0017)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getExercises).mockResolvedValue(EXERCISES);
    vi.mocked(getRoutineById).mockResolvedValue(ROUTINE);
    vi.mocked(deleteRoutine).mockResolvedValue(undefined);
  });

  it('AC-0017-13: "Eliminar Rutina" abre un diálogo; cancelar no borra y confirmar llama a deleteRoutine con el id', async () => {
    const confirmSpy = vi.spyOn(window, 'confirm');
    const user = userEvent.setup();
    renderModal();

    await user.click(await screen.findByRole('button', { name: /Eliminar Rutina/ }));
    let dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('¿Eliminar esta rutina?')).toBeInTheDocument();

    await user.click(within(dialog).getByRole('button', { name: 'Cancelar' }));
    expect(deleteRoutine).not.toHaveBeenCalled();

    await user.click(screen.getByRole('button', { name: /Eliminar Rutina/ }));
    dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Confirmar' }));

    await vi.waitFor(() => expect(deleteRoutine).toHaveBeenCalled());
    expect(vi.mocked(deleteRoutine).mock.calls[0][0]).toBe(5);
    expect(confirmSpy).not.toHaveBeenCalled();
  });
});
