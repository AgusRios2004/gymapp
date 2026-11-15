import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { DoorOpen, Pencil, Plus, Power, RotateCcw } from 'lucide-react';
import { toast } from 'react-toastify';
import type { AxiosError } from 'axios';
import { createSpace, getSpaces, setSpaceStatus, updateSpace } from '../services/spaceService';
import Button from '../components/ui/Button';
import Modal from '../components/ui/Modal';
import ConfirmModal from '../components/ui/ConfirmModal';
import { Input } from '../components/ui/Input';
import { EmptyState } from '../components/ui/EmptyState';
import { Skeleton } from '../components/ui/Skeleton';
import type { GymSpace } from '../types';
import type { ApiResponse } from '../types/api.types';

// El backend siempre devuelve un `message` en español: se muestra literal (PRD_REFACTOR).
const errorMessage = (error: AxiosError<ApiResponse<unknown>>, fallback: string) =>
  error.response?.data?.message || fallback;

export default function SpacesPage() {
  const queryClient = useQueryClient();
  const [isFormOpen, setIsFormOpen] = useState(false);
  const [editingSpace, setEditingSpace] = useState<GymSpace | null>(null);
  const [name, setName] = useState('');
  const [spaceToDeactivate, setSpaceToDeactivate] = useState<GymSpace | null>(null);

  const { data: spaces = [], isLoading, isError } = useQuery<GymSpace[]>({
    queryKey: ['spaces'],
    queryFn: getSpaces,
  });

  const closeForm = () => {
    setIsFormOpen(false);
    setEditingSpace(null);
    setName('');
  };

  const saveMutation = useMutation({
    mutationFn: (data: { id: number | null; name: string }) =>
      data.id === null ? createSpace(data.name) : updateSpace(data.id, data.name),
    onSuccess: (_saved, variables) => {
      queryClient.invalidateQueries({ queryKey: ['spaces'] });
      toast.success(variables.id === null ? 'Espacio creado' : 'Espacio actualizado');
      closeForm();
    },
    onError: (error: AxiosError<ApiResponse<unknown>>) =>
      toast.error(errorMessage(error, 'No se pudo guardar el espacio')),
  });

  const statusMutation = useMutation({
    mutationFn: (data: { id: number; active: boolean }) => setSpaceStatus(data.id, data.active),
    onSuccess: (_saved, variables) => {
      queryClient.invalidateQueries({ queryKey: ['spaces'] });
      toast.success(variables.active ? 'Espacio reactivado' : 'Espacio dado de baja');
      setSpaceToDeactivate(null);
    },
    onError: (error: AxiosError<ApiResponse<unknown>>) =>
      toast.error(errorMessage(error, 'No se pudo cambiar el estado del espacio')),
  });

  const openCreate = () => {
    setEditingSpace(null);
    setName('');
    setIsFormOpen(true);
  };

  const openRename = (space: GymSpace) => {
    setEditingSpace(space);
    setName(space.name);
    setIsFormOpen(true);
  };

  return (
    <div className="space-y-8 animate-in fade-in duration-500">
      <div className="flex flex-col sm:flex-row justify-between items-start sm:items-center gap-4">
        <div>
          <h1 className="text-3xl font-bold text-slate-900">Espacios</h1>
          <p className="text-slate-500">Salas, salones y lugares donde se dictan las clases</p>
        </div>
        <Button onClick={openCreate} className="w-full sm:w-auto gap-2 rounded-2xl">
          <Plus size={20} /> Nuevo espacio
        </Button>
      </div>

      {isLoading ? (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6" aria-busy="true">
          {[0, 1, 2].map((i) => (
            <Skeleton key={i} className="h-24 w-full" shape="card" />
          ))}
        </div>
      ) : isError ? (
        <EmptyState variant="error" icon={<DoorOpen size={24} />} title="No pudimos cargar los espacios" />
      ) : spaces.length === 0 ? (
        <EmptyState
          icon={<DoorOpen size={24} />}
          title="Todavía no hay espacios"
          description="Creá el primero para poder asignarlo a las clases."
        />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {spaces.map((space) => (
            <div
              key={space.id}
              className={`bg-white p-5 rounded-3xl border flex items-center justify-between gap-3 ${
                space.active ? 'border-slate-200 shadow-sm' : 'border-slate-200 bg-slate-50 opacity-70'
              }`}
            >
              <div className="flex items-center gap-3 min-w-0">
                <div
                  className={`w-11 h-11 shrink-0 rounded-2xl flex items-center justify-center ${
                    space.active ? 'bg-emerald-50 text-emerald-600' : 'bg-slate-200 text-slate-500'
                  }`}
                >
                  <DoorOpen size={20} />
                </div>
                <div className="min-w-0">
                  <h3 className="text-base font-bold text-slate-900 truncate">{space.name}</h3>
                  {!space.active && (
                    <span className="text-[10px] font-bold uppercase text-rose-600">Inactivo</span>
                  )}
                </div>
              </div>
              <div className="flex gap-1 shrink-0">
                <button
                  type="button"
                  aria-label={`Renombrar ${space.name}`}
                  onClick={() => openRename(space)}
                  className="min-h-11 min-w-11 flex items-center justify-center text-slate-400 hover:text-emerald-600 hover:bg-emerald-50 rounded-xl transition-all"
                >
                  <Pencil size={18} />
                </button>
                {space.active ? (
                  <button
                    type="button"
                    aria-label={`Dar de baja ${space.name}`}
                    onClick={() => setSpaceToDeactivate(space)}
                    className="min-h-11 min-w-11 flex items-center justify-center text-slate-400 hover:text-rose-600 hover:bg-rose-50 rounded-xl transition-all"
                  >
                    <Power size={18} />
                  </button>
                ) : (
                  <button
                    type="button"
                    aria-label={`Reactivar ${space.name}`}
                    onClick={() => statusMutation.mutate({ id: space.id, active: true })}
                    className="min-h-11 min-w-11 flex items-center justify-center text-slate-400 hover:text-emerald-600 hover:bg-emerald-50 rounded-xl transition-all"
                  >
                    <RotateCcw size={18} />
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      <Modal isOpen={isFormOpen} onClose={closeForm} title={editingSpace ? 'Renombrar espacio' : 'Nuevo espacio'}>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            saveMutation.mutate({ id: editingSpace?.id ?? null, name });
          }}
          className="space-y-4"
        >
          <Input
            label="Nombre del espacio"
            placeholder="Ej: Sala 1"
            required
            value={name}
            onChange={(e) => setName(e.target.value)}
          />
          <div className="flex gap-3 pt-4">
            <Button variant="outline" type="button" className="flex-1" onClick={closeForm}>
              Cancelar
            </Button>
            <Button type="submit" className="flex-1" isLoading={saveMutation.isPending}>
              {editingSpace ? 'Guardar cambios' : 'Crear espacio'}
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmModal
        isOpen={!!spaceToDeactivate}
        onClose={() => setSpaceToDeactivate(null)}
        onConfirm={() => spaceToDeactivate && statusMutation.mutate({ id: spaceToDeactivate.id, active: false })}
        variant="danger"
        title="¿Dar de baja el espacio?"
        description={`"${spaceToDeactivate?.name}" no se va a poder elegir en clases nuevas. Las clases que ya lo usan lo siguen mostrando y se puede reactivar cuando quieras.`}
        confirmText="Dar de baja"
        isLoading={statusMutation.isPending}
      />
    </div>
  );
}
