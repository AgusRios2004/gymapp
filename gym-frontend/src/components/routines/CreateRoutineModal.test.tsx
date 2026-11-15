import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import CreateRoutineModal from './CreateRoutineModal';
import { createRoutine } from '../../services/routineService';
import { getExercises, type Exercise } from '../../services/exerciseService';

vi.mock('../../services/routineService');
vi.mock('../../services/exerciseService');
vi.mock('react-toastify', () => ({ toast: { success: vi.fn(), error: vi.fn() } }));

// A propósito fuera del orden de MUSCLE_GROUPS, y con un grupo que no está en la lista.
const EXERCISES: Exercise[] = [
  { id: 1, name: 'Sentadilla', muscleGroup: 'Piernas' },
  { id: 2, name: 'Press banca', muscleGroup: 'Pecho' },
  { id: 3, name: 'Plancha', muscleGroup: 'Core' },
  { id: 4, name: 'Estiramiento de cadera', muscleGroup: 'Flexibilidad' },
  { id: 5, name: 'Aperturas con mancuernas', muscleGroup: 'Pecho' },
];

function renderModal() {
  render(
    <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
      <CreateRoutineModal isOpen onClose={vi.fn()} />
    </QueryClientProvider>,
  );
}

async function armarRutinaConUnaFila(user: ReturnType<typeof userEvent.setup>) {
  await user.type(screen.getByPlaceholderText('Ej: Hipertrofia 4 días'), 'Rutina de prueba');
  await user.type(screen.getByPlaceholderText('Describe el objetivo principal...'), 'Ganar fuerza');
  await user.click(screen.getByRole('button', { name: '+ Agregar Día' }));
  await user.click(screen.getByRole('button', { name: '+ Agregar Ejercicio' }));
}

describe('CreateRoutineModal - selector de ejercicio con buscador (spec 0017)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(getExercises).mockResolvedValue(EXERCISES);
    vi.mocked(createRoutine).mockResolvedValue({ id: 99 } as never);
  });

  it('AC-0017-06: cada fila tiene un combobox "Ejercicio" agrupado por MUSCLE_GROUPS, busca por grupo y crea con el idExercise elegido', async () => {
    const user = userEvent.setup();
    renderModal();
    await armarRutinaConUnaFila(user);

    expect(document.body.querySelectorAll('select')).toHaveLength(0);
    const combobox = screen.getByRole('combobox', { name: 'Ejercicio' });
    await user.click(combobox);

    const listbox = await screen.findByRole('listbox');
    await within(listbox).findAllByRole('option');
    const headers = within(listbox).getAllByRole('presentation').map((h) => h.textContent);
    expect(headers).toEqual(['Pecho', 'Piernas', 'Core', 'Flexibilidad']);

    await user.type(combobox, 'pecho');
    const opciones = within(screen.getByRole('listbox')).getAllByRole('option');
    expect(opciones.map((o) => o.textContent)).toEqual(['Press banca', 'Aperturas con mancuernas']);

    await user.click(screen.getByRole('option', { name: 'Press banca' }));
    await user.click(screen.getByRole('button', { name: 'Crear Rutina' }));

    await vi.waitFor(() => expect(createRoutine).toHaveBeenCalledTimes(1));
    const payload = vi.mocked(createRoutine).mock.calls[0][0] as unknown as {
      days: { exercises: { idExercise: number }[] }[];
    };
    expect(payload.days[0].exercises[0].idExercise).toBe(2);
  });

  it('AC-0017-07: crear con una fila sin ejercicio no llama a createRoutine y avisa "Debes seleccionar un ejercicio"', async () => {
    const user = userEvent.setup();
    renderModal();
    await armarRutinaConUnaFila(user);

    await user.click(screen.getByRole('button', { name: 'Crear Rutina' }));

    expect(await screen.findByText(/Debes seleccionar un ejercicio/)).toBeInTheDocument();
    expect(createRoutine).not.toHaveBeenCalled();
  });
});
