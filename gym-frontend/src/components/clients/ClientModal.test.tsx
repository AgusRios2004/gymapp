import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import ClientModal from './ClientModal';

// T-09: el DNI es obligatorio (ClientSchema.dni ya lo exige); sin él, el submit no debe llamar a
// onSave y el campo debe mostrar el error de Zod.
describe('ClientModal - DNI obligatorio (T-09)', () => {
  it('sin DNI no llama a onSave y muestra el error en el campo', async () => {
    const onSave = vi.fn();
    const user = userEvent.setup();
    render(<ClientModal isOpen={true} onClose={vi.fn()} onSave={onSave} />);

    await user.type(screen.getByPlaceholderText('Ej. Juan'), 'Juan');
    await user.type(screen.getByPlaceholderText('Ej. Pérez'), 'Pérez');
    await user.type(screen.getByPlaceholderText('Teléfono'), '1122334455');

    await user.click(screen.getByRole('button', { name: /Guardar Alumno/i }));

    expect(onSave).not.toHaveBeenCalled();
    expect(await screen.findByText('El DNI es requerido')).toBeInTheDocument();
  });

  it('con todos los campos completos llama a onSave con los datos cargados', async () => {
    const onSave = vi.fn();
    const user = userEvent.setup();
    render(<ClientModal isOpen={true} onClose={vi.fn()} onSave={onSave} />);

    await user.type(screen.getByPlaceholderText('Ej. Juan'), 'Juan');
    await user.type(screen.getByPlaceholderText('Ej. Pérez'), 'Pérez');
    await user.type(screen.getByPlaceholderText('DNI'), '30111222');
    await user.type(screen.getByPlaceholderText('Teléfono'), '1122334455');

    await user.click(screen.getByRole('button', { name: /Guardar Alumno/i }));

    expect(onSave).toHaveBeenCalledTimes(1);
    expect(onSave).toHaveBeenCalledWith(
      expect.objectContaining({ name: 'Juan', lastName: 'Pérez', dni: '30111222', phone: '1122334455' }),
    );
  });
});

// Spec 0017 (DES-15): cerrar el formulario con datos sin guardar pregunta con ConfirmModal.
describe('ClientModal - cerrar sin guardar con ConfirmModal (spec 0017)', () => {
  it('AC-0017-14: la X abre "¿Cerrar sin guardar?"; cancelar deja el formulario con lo escrito y confirmar llama a onClose', async () => {
    const onClose = vi.fn();
    const confirmSpy = vi.spyOn(window, 'confirm');
    const user = userEvent.setup();
    render(<ClientModal isOpen={true} onClose={onClose} onSave={vi.fn()} />);

    await user.type(screen.getByPlaceholderText('Ej. Juan'), 'Juan');
    await user.click(screen.getByRole('button', { name: 'Cerrar' }));

    expect(screen.getByText('¿Cerrar sin guardar?')).toBeInTheDocument();
    expect(onClose).not.toHaveBeenCalled();

    // El formulario también tiene un "Cancelar": el de la confirmación es el del diálogo que la contiene.
    const confirmDialog = () => screen.getByText('¿Cerrar sin guardar?').closest('[role="dialog"]') as HTMLElement;
    await user.click(within(confirmDialog()).getByRole('button', { name: 'Cancelar' }));

    expect(screen.queryByText('¿Cerrar sin guardar?')).not.toBeInTheDocument();
    expect(onClose).not.toHaveBeenCalled();
    expect(screen.getByPlaceholderText('Ej. Juan')).toHaveValue('Juan');

    await user.click(screen.getByRole('button', { name: 'Cerrar' }));
    await user.click(within(confirmDialog()).getByRole('button', { name: 'Confirmar' }));

    expect(onClose).toHaveBeenCalledTimes(1);
    expect(confirmSpy).not.toHaveBeenCalled();
  });
});
