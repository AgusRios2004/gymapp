import { render, screen, within, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { describe, expect, it, vi, beforeEach, afterEach } from 'vitest';
import ClassesPage from './ClassesPage';
import { getClasses, createClass, updateClass, getStudentsByClass } from '../services/classService';
import { getSpaces } from '../services/spaceService';
import { toast } from 'react-toastify';
import { getProfessors } from '../services/professorService';
import { getRoutines } from '../services/routineService';
import { getAllClientsList } from '../services/clientService';
import { getAssistanceByDate, registerAssistance } from '../services/assistanceService';
import type { Client, GroupClass, GymSpace, Professor } from '../types';

vi.mock('../services/classService');
vi.mock('../services/professorService');
vi.mock('../services/routineService');
vi.mock('../services/clientService');
vi.mock('../services/assistanceService');
vi.mock('../services/spaceService');
vi.mock('react-toastify', () => ({ toast: { success: vi.fn(), error: vi.fn(), warning: vi.fn() } }));

const PROFESSOR: Professor = {
  id: 9,
  name: 'Hugo',
  lastName: 'Ibarra',
  dni: '91111222',
  phone: '1188990011',
  active: true,
};

// Spec 0003: GroupClass todavía declara `dayOfWeek: string` (T3 lo reemplaza por `daysOfWeek:
// string[]`). Estos fixtures ya usan el contrato nuevo; el cast refleja que el tipo real
// (`GroupClass`) no lo soporta hasta esa tarea.
const CLASS_MONDAY_WEDNESDAY = {
  id: 1,
  className: 'Funcional',
  professor: PROFESSOR,
  daysOfWeek: ['MONDAY', 'WEDNESDAY'],
  startTime: '10:00',
  endTime: '11:00',
  capacity: 20,
};

// Se mantiene también el `dayOfWeek` viejo (MONDAY) para que la clase aparezca hoy en la vista
// semanal (que todavía filtra por ese campo, AC-0003-09) y así se pueda llegar al botón de editar;
// lo que este fixture ejercita es la precarga de checkboxes en el formulario (AC-0003-11), no la
// vista semanal.
const CLASS_MONDAY_FRIDAY = {
  id: 2,
  className: 'Spinning',
  professor: PROFESSOR,
  dayOfWeek: 'MONDAY',
  daysOfWeek: ['MONDAY', 'FRIDAY'],
  startTime: '18:00',
  endTime: '19:00',
  capacity: 15,
};

const SPACE_ACTIVE: GymSpace = { id: 1, name: 'Sala 1', active: true };
const SPACE_OTHER: GymSpace = { id: 3, name: 'Exterior', active: true };
const SPACE_INACTIVE: GymSpace = { id: 2, name: 'Depósito', active: false };

function renderClassesPage() {
  const queryClient = new QueryClient({ defaultOptions: { queries: { retry: false } } });
  return render(
    <QueryClientProvider client={queryClient}>
      <ClassesPage />
    </QueryClientProvider>,
  );
}

// Elige un espacio en el SearchableSelect "Espacio" del diálogo.
async function pickSpace(user: ReturnType<typeof userEvent.setup>, dialog: HTMLElement, name: string) {
  await user.click(await within(dialog).findByRole('combobox', { name: 'Espacio' }));
  await user.click(within(dialog).getByRole('option', { name }));
}

function getDayColumn(dayLabel: string) {
  const heading = screen.getByRole('heading', { name: dayLabel });
  return heading.parentElement!.parentElement as HTMLElement;
}

// Scopeado a una columna de día: una clase multi-día (AC-0003-09) aparece en más de una
// columna, así que buscar el heading en todo el documento es ambiguo.
function getClassCard(className: string, dayLabel: string) {
  const column = getDayColumn(dayLabel);
  const heading = within(column).getByRole('heading', { level: 4, name: className });
  return heading.parentElement!.parentElement!.parentElement as HTMLElement;
}

beforeEach(() => {
  vi.mocked(getProfessors).mockResolvedValue([PROFESSOR]);
  vi.mocked(getRoutines).mockResolvedValue([]);
  vi.mocked(getAllClientsList).mockResolvedValue([]);
  vi.mocked(getAssistanceByDate).mockResolvedValue([]);
  vi.mocked(getSpaces).mockResolvedValue([SPACE_ACTIVE, SPACE_INACTIVE, SPACE_OTHER]);
  vi.mocked(createClass).mockReset();
  vi.mocked(updateClass).mockReset();
  vi.mocked(toast.error).mockClear();
  vi.mocked(toast.warning).mockClear();
});

// AC-0003-09: una clase con daysOfWeek: ["MONDAY","WEDNESDAY"] aparece en las columnas Lunes y
// Miércoles de la vista semanal, y no en Martes. Hoy la vista filtra por `c.dayOfWeek === day`, que
// no existe en el fixture (ya migrado al contrato nuevo), así que la clase no aparece en ninguna
// columna.
describe('ClassesPage - vista semanal con varios días (AC-0003-09)', () => {
  it('muestra la clase en Lunes y Miércoles, y no en Martes', async () => {
    vi.mocked(getClasses).mockResolvedValue([CLASS_MONDAY_WEDNESDAY] as unknown as GroupClass[]);
    renderClassesPage();

    await waitFor(() => {
      expect(within(getDayColumn('Lunes')).getByText('Funcional')).toBeInTheDocument();
    });
    expect(within(getDayColumn('Miércoles')).getByText('Funcional')).toBeInTheDocument();
    expect(within(getDayColumn('Martes')).queryByText('Funcional')).not.toBeInTheDocument();
  });
});

// AC-0003-12: en el selector de clase del modal "Registro Rápido de Alumno", la opción de una clase
// con daysOfWeek: ["MONDAY","WEDNESDAY"] muestra "Lunes" y "Miércoles". Hoy esa opción arma el texto
// con `TRANSLATIONS[c.dayOfWeek]`, que no existe en el fixture.
describe('ClassesPage - selector de clase al asignar un alumno (AC-0003-12)', () => {
  it('la opción de la clase muestra Lunes y Miércoles', async () => {
    vi.mocked(getClasses).mockResolvedValue([CLASS_MONDAY_WEDNESDAY] as unknown as GroupClass[]);
    const user = userEvent.setup();
    renderClassesPage();

    await user.click(screen.getByRole('button', { name: /Nuevo Alumno/i }));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('Registro Rápido de Alumno')).toBeInTheDocument();

    const classCombobox = await within(dialog).findByRole('combobox', { name: 'Inscribir en Clase' });
    await user.click(classCombobox);

    const classOption = within(dialog).getByRole('option', { name: /Funcional/ });
    expect(classOption.textContent).toContain('Lunes');
    expect(classOption.textContent).toContain('Miércoles');
  });
});

// AC-0003-10: en el formulario de nueva clase, elegir Lunes y Viernes y guardar llama a createClass
// con daysOfWeek que contiene MONDAY y FRIDAY; sin ningún día elegido, createClass no se llama. Hoy
// el día es un único <select> (siempre tiene un valor), así que no hay forma de "no elegir día", y
// no hay checkboxes por día para elegir varios.
describe('ClassesPage - formulario de nueva clase con varios días (AC-0003-10)', () => {
  async function fillCommonFields(user: ReturnType<typeof userEvent.setup>, dialog: HTMLElement) {
    await user.type(within(dialog).getByRole('textbox'), 'Funcional');
    const professorCombobox = await within(dialog).findByRole('combobox', { name: 'Profesor' });
    await user.click(professorCombobox);
    await user.click(within(dialog).getByRole('option', { name: `${PROFESSOR.name} ${PROFESSOR.lastName}` }));
    await pickSpace(user, dialog, 'Sala 1');
  }

  it('sin ningún día elegido no llama a createClass', async () => {
    vi.mocked(getClasses).mockResolvedValue([]);
    const user = userEvent.setup();
    renderClassesPage();

    await user.click(screen.getByRole('button', { name: /Nueva Clase/i }));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('Programar Nueva Clase')).toBeInTheDocument();
    await fillCommonFields(user, dialog);

    await user.click(within(dialog).getByRole('button', { name: /Crear Clase/i }));

    expect(createClass).not.toHaveBeenCalled();
  });

  it('elegir Lunes y Viernes llama a createClass con daysOfWeek que contiene MONDAY y FRIDAY', async () => {
    vi.mocked(getClasses).mockResolvedValue([]);
    const user = userEvent.setup();
    renderClassesPage();

    await user.click(screen.getByRole('button', { name: /Nueva Clase/i }));
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('Programar Nueva Clase')).toBeInTheDocument();
    await fillCommonFields(user, dialog);

    await user.click(within(dialog).getByRole('checkbox', { name: /Lunes/i }));
    await user.click(within(dialog).getByRole('checkbox', { name: /Viernes/i }));
    await user.click(within(dialog).getByRole('button', { name: /Crear Clase/i }));

    expect(createClass).toHaveBeenCalledTimes(1);
    const payload = vi.mocked(createClass).mock.calls[0][0] as unknown as { daysOfWeek: string[] };
    expect(payload.daysOfWeek).toEqual(expect.arrayContaining(['MONDAY', 'FRIDAY']));
  });
});

// AC-0003-11: al abrir la edición de una clase con daysOfWeek: ["MONDAY","FRIDAY"], los controles de
// Lunes y Viernes aparecen marcados y el resto no. Hoy no hay controles por día (checkbox), solo un
// <select> de un único día.
describe('ClassesPage - formulario de edición precarga los días (AC-0003-11)', () => {
  it('marca Lunes y Viernes, y deja el resto sin marcar', async () => {
    vi.mocked(getClasses).mockResolvedValue([CLASS_MONDAY_FRIDAY] as unknown as GroupClass[]);
    const user = userEvent.setup();
    renderClassesPage();

    const card = await waitFor(() => getClassCard('Spinning', 'Viernes'));
    const [editButton] = within(card).getAllByRole('button');
    await user.click(editButton);

    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('Editar Clase')).toBeInTheDocument();

    expect(within(dialog).getByRole('checkbox', { name: /Lunes/i })).toBeChecked();
    expect(within(dialog).getByRole('checkbox', { name: /Viernes/i })).toBeChecked();
    expect(within(dialog).getByRole('checkbox', { name: /Martes/i })).not.toBeChecked();
  });
});

// Spec 0008: la asistencia marcada desde una clase a las 22:40 no puede quedar con el día siguiente.
describe('ClassesPage - asistencia desde una clase en hora local (spec 0008)', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date('2026-09-24T22:40:00-03:00'));
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('AC-0008-08: marcar la asistencia de un alumno a las 22:40 la registra con la fecha local', async () => {
    const student: Client = { id: 21, name: 'Mora', lastName: 'Diaz', dni: '42333444', phone: '1100000002', active: true };
    vi.mocked(getClasses).mockResolvedValue([CLASS_MONDAY_WEDNESDAY] as unknown as GroupClass[]);
    vi.mocked(getStudentsByClass).mockResolvedValue([student]);
    vi.mocked(registerAssistance).mockResolvedValue(undefined as never);
    const user = userEvent.setup();
    renderClassesPage();

    await waitFor(() => expect(within(getDayColumn('Lunes')).getByText('Funcional')).toBeInTheDocument());
    await user.click(within(getClassCard('Funcional', 'Lunes')).getByRole('button', { name: /Alumnos/ }));
    await user.click(await screen.findByTitle('Marcar asistencia'));

    await waitFor(() => expect(registerAssistance).toHaveBeenCalled());
    expect(vi.mocked(registerAssistance).mock.calls[0][0]).toMatchObject({ idClient: 21, date: '2026-09-24' });
  });
});

// Spec 0011: una respuesta rota de /api/classes se convertía en [] y la página decía "Sin clases
// programadas" en todos los días, sin ningún aviso.
describe('ClassesPage - estado de error al cargar las clases (spec 0011)', () => {
  it('AC-0011-06: si getClasses rechaza, se ve el error y ninguna columna con "Sin clases programadas"', async () => {
    vi.mocked(getClasses).mockRejectedValue(new Error('Network Error'));
    renderClassesPage();

    expect(await screen.findByText('No pudimos cargar las clases')).toBeInTheDocument();
    expect(screen.queryByText('Sin clases programadas')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: /Nueva Clase/i })).toBeInTheDocument();
  });

  it.each([
    ['undefined', undefined],
    ['un string', '{"data":[{"id":1,"routine":{"clients":[{"routineActive"'],
  ])('AC-0011-07: si getClasses resuelve %s, se ve el mismo estado de error', async (_label, response) => {
    vi.mocked(getClasses).mockResolvedValue(response as unknown as GroupClass[]);
    renderClassesPage();

    expect(await screen.findByText('No pudimos cargar las clases')).toBeInTheDocument();
    expect(screen.queryByText('Sin clases programadas')).not.toBeInTheDocument();
  });

  it('AC-0011-08: si getClasses resuelve [], se ven las columnas con "Sin clases programadas" y no el error', async () => {
    vi.mocked(getClasses).mockResolvedValue([]);
    renderClassesPage();

    expect(await screen.findAllByText('Sin clases programadas')).toHaveLength(6);
    expect(screen.queryByText('No pudimos cargar las clases')).not.toBeInTheDocument();
  });
});

// Spec 0006: el espacio es obligatorio en los dos formularios (alta y edición), que están duplicados.
describe('ClassesPage - espacio en el formulario de clases (spec 0006)', () => {
  const SPINNING_WITH_SPACE = { ...CLASS_MONDAY_FRIDAY, space: SPACE_ACTIVE };

  async function openCreateForm(user: ReturnType<typeof userEvent.setup>) {
    await user.click(screen.getByRole('button', { name: /Nueva Clase/i }));
    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByRole('textbox'), 'Funcional');
    await user.click(await within(dialog).findByRole('combobox', { name: 'Profesor' }));
    await user.click(within(dialog).getByRole('option', { name: `${PROFESSOR.name} ${PROFESSOR.lastName}` }));
    await user.click(within(dialog).getByRole('checkbox', { name: /Lunes/i }));
    return dialog;
  }

  async function openEditForm(user: ReturnType<typeof userEvent.setup>, c: unknown) {
    vi.mocked(getClasses).mockResolvedValue([c] as unknown as GroupClass[]);
    renderClassesPage();
    const card = await waitFor(() => getClassCard((c as GroupClass).className, 'Viernes'));
    await user.click(within(card).getAllByRole('button')[0]);
    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('Editar Clase')).toBeInTheDocument();
    return dialog;
  }

  it('AC-0006-19: en nueva clase el selector ofrece solo los espacios activos y guardar manda el spaceId elegido', async () => {
    vi.mocked(getClasses).mockResolvedValue([]);
    const user = userEvent.setup();
    renderClassesPage();
    const dialog = await openCreateForm(user);

    await user.click(await within(dialog).findByRole('combobox', { name: 'Espacio' }));
    expect(within(dialog).getByRole('option', { name: 'Sala 1' })).toBeInTheDocument();
    expect(within(dialog).getByRole('option', { name: 'Exterior' })).toBeInTheDocument();
    expect(within(dialog).queryByRole('option', { name: 'Depósito' })).not.toBeInTheDocument();
    await user.click(within(dialog).getByRole('option', { name: 'Exterior' }));
    await user.click(within(dialog).getByRole('button', { name: /Crear Clase/i }));

    expect(createClass).toHaveBeenCalledTimes(1);
    expect(vi.mocked(createClass).mock.calls[0][0]).toMatchObject({ spaceId: String(SPACE_OTHER.id) });
  });

  it('AC-0006-19: en nueva clase, sin espacio elegido no se llama a createClass y se avisa', async () => {
    vi.mocked(getClasses).mockResolvedValue([]);
    const user = userEvent.setup();
    renderClassesPage();
    const dialog = await openCreateForm(user);

    await user.click(within(dialog).getByRole('button', { name: /Crear Clase/i }));

    expect(createClass).not.toHaveBeenCalled();
    expect(toast.warning).toHaveBeenCalledWith(expect.stringMatching(/espacio/i));
  });

  it('AC-0006-19: en edición el selector ofrece solo los espacios activos y guardar manda el spaceId elegido', async () => {
    vi.mocked(updateClass).mockResolvedValue(SPINNING_WITH_SPACE as unknown as GroupClass);
    const user = userEvent.setup();
    const dialog = await openEditForm(user, SPINNING_WITH_SPACE);

    await user.click(within(dialog).getByRole('combobox', { name: 'Espacio' }));
    expect(within(dialog).queryByRole('option', { name: 'Depósito' })).not.toBeInTheDocument();
    await user.click(within(dialog).getByRole('option', { name: 'Exterior' }));
    await user.click(within(dialog).getByRole('button', { name: /Guardar Cambios/i }));

    expect(updateClass).toHaveBeenCalledTimes(1);
    expect(vi.mocked(updateClass).mock.calls[0][0]).toBe(2);
    expect(vi.mocked(updateClass).mock.calls[0][1]).toMatchObject({ spaceId: String(SPACE_OTHER.id) });
  });

  it('AC-0006-19: en edición, una clase vieja sin espacio no se puede guardar hasta elegir uno', async () => {
    const user = userEvent.setup();
    const dialog = await openEditForm(user, { ...CLASS_MONDAY_FRIDAY, space: null });

    await user.click(within(dialog).getByRole('button', { name: /Guardar Cambios/i }));

    expect(updateClass).not.toHaveBeenCalled();
    expect(toast.warning).toHaveBeenCalledWith(expect.stringMatching(/espacio/i));
  });

  it('AC-0006-20: al editar una clase cuyo espacio está inactivo, el selector lo muestra seleccionado', async () => {
    const user = userEvent.setup();
    const dialog = await openEditForm(user, { ...CLASS_MONDAY_FRIDAY, space: SPACE_INACTIVE });

    expect(within(dialog).getByRole('combobox', { name: 'Espacio' })).toHaveValue('Depósito');
  });

  it('AC-0006-20: guardar sin tocar el espacio inactivo manda ese mismo spaceId', async () => {
    vi.mocked(updateClass).mockResolvedValue(CLASS_MONDAY_FRIDAY as unknown as GroupClass);
    const user = userEvent.setup();
    const dialog = await openEditForm(user, { ...CLASS_MONDAY_FRIDAY, space: SPACE_INACTIVE });

    await user.click(within(dialog).getByRole('button', { name: /Guardar Cambios/i }));

    expect(vi.mocked(updateClass).mock.calls[0][1]).toMatchObject({ spaceId: String(SPACE_INACTIVE.id) });
  });

  it('AC-0006-21: si createClass rechaza con un 409, se muestra su message en un toast y el modal sigue abierto con lo cargado', async () => {
    const message = 'El espacio Sala 1 ya está ocupado el lunes de 10:00 a 11:00 por la clase Crossfit.';
    vi.mocked(getClasses).mockResolvedValue([]);
    vi.mocked(createClass).mockRejectedValue({ response: { status: 409, data: { message } } });
    const user = userEvent.setup();
    renderClassesPage();
    const dialog = await openCreateForm(user);
    await pickSpace(user, dialog, 'Sala 1');

    await user.click(within(dialog).getByRole('button', { name: /Crear Clase/i }));

    await waitFor(() => expect(toast.error).toHaveBeenCalledWith(expect.stringContaining(message)));
    expect(screen.getByRole('dialog')).toBeInTheDocument();
    expect(within(screen.getByRole('dialog')).getByRole('textbox')).toHaveValue('Funcional');
    expect(within(screen.getByRole('dialog')).getByRole('combobox', { name: 'Espacio' })).toHaveValue('Sala 1');
  });

  it('AC-0006-21: lo mismo al editar: el 409 de updateClass se muestra en un toast y el modal sigue abierto', async () => {
    const message = 'El profesor Hugo Ibarra ya da la clase Crossfit el lunes de 10:00 a 11:00.';
    vi.mocked(updateClass).mockRejectedValue({ response: { status: 409, data: { message } } });
    const user = userEvent.setup();
    const dialog = await openEditForm(user, SPINNING_WITH_SPACE);

    await user.click(within(dialog).getByRole('button', { name: /Guardar Cambios/i }));

    await waitFor(() => expect(toast.error).toHaveBeenCalledWith(expect.stringContaining(message)));
    expect(screen.getByRole('dialog')).toBeInTheDocument();
  });

  it('AC-0006-22: la card muestra el nombre del espacio, o "Sin espacio" si la clase no tiene', async () => {
    vi.mocked(getClasses).mockResolvedValue([
      { ...CLASS_MONDAY_WEDNESDAY, space: SPACE_ACTIVE },
      { ...CLASS_MONDAY_FRIDAY, space: null },
    ] as unknown as GroupClass[]);
    renderClassesPage();

    await waitFor(() => expect(within(getDayColumn('Lunes')).getByText('Funcional')).toBeInTheDocument());
    expect(within(getClassCard('Funcional', 'Lunes')).getByText('Sala 1')).toBeInTheDocument();
    expect(within(getClassCard('Spinning', 'Viernes')).getByText('Sin espacio')).toBeInTheDocument();
  });
});
