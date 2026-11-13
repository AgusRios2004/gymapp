import React, { useEffect, useMemo } from 'react';
import ReactDOM from 'react-dom';
import { useForm, useFieldArray, Controller, type Control, type UseFormRegister, type UseFormGetValues, type Resolver } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { toast } from 'react-toastify';
import { X, Plus, Trash2, Dumbbell, ChevronUp, ChevronDown } from 'lucide-react';

import { RoutineSchema } from '../../types/schema.type';
import { updateRoutine, getRoutineById, deleteRoutine } from '../../services/routineService';
import { getExercises, createExercise, type Exercise } from '../../services/exerciseService';
import CreateExerciseModal from '../exercises/CreateExerciseModal';
import type { Routine } from '../../types/index';
import type { z } from 'zod';
import Button from '../ui/Button';
import ConfirmModal from '../ui/ConfirmModal';
import { Input } from '../ui/Input';
import { useEscapeKey } from '../../hooks/useEscapeKey';
import { SearchableSelect } from '../ui/SearchableSelect';
import { exerciseGroupLabel, matchesExercise, sortByMuscleGroup } from '../../utils/exercises';

type RoutineFormData = z.infer<typeof RoutineSchema>;

interface EditRoutineModalProps {
  isOpen: boolean;
  onClose: () => void;
  routine: Routine | null;
}

// Referencia estable: un `= []` nuevo en cada render volvía a disparar el efecto que hace `reset` del formulario.
const NO_EXERCISES: Exercise[] = [];

const EditRoutineModal: React.FC<EditRoutineModalProps> = ({ isOpen, onClose, routine }) => {
  const queryClient = useQueryClient();

  // 1. Obtener lista de ejercicios para el selector
  const { data: exercisesList = NO_EXERCISES } = useQuery({
    queryKey: ['exercises'],
    queryFn: getExercises,
    enabled: isOpen, // Solo cargar cuando el modal se abre
  });

  // 1.5 Obtener la rutina completa (con ejercicios) por ID para asegurar que tenemos todos los detalles
  const { data: fullRoutine } = useQuery({
    queryKey: ['routine', routine?.id],
    queryFn: () => getRoutineById(routine!.id),
    enabled: isOpen && !!routine?.id,
  });

  const {
    register,
    control,
    handleSubmit,
    reset,
    getValues,
    setValue,
    formState: { errors, isSubmitting },
  } = useForm<RoutineFormData>({
    resolver: zodResolver(RoutineSchema) as Resolver<RoutineFormData>,
    defaultValues: {
      name: '',
      goal: '',
      active: true,
      days: [],
    },
  });

  const [isConfirmingDelete, setIsConfirmingDelete] = React.useState(false);
  const [exerciseModalTarget, setExerciseModalTarget] = React.useState<{ nestIndex: number, k: number } | null>(null);

  const createExerciseMutation = useMutation({
    mutationFn: createExercise,
    onSuccess: (newExercise) => {
      queryClient.setQueryData(['exercises'], (old: Exercise[] | undefined) => old ? [...old, newExercise] : [newExercise]);
      queryClient.invalidateQueries({ queryKey: ['exercises'] });
      
      if (exerciseModalTarget) {
        setValue(`days.${exerciseModalTarget.nestIndex}.routineExercises.${exerciseModalTarget.k}.exerciseId`, newExercise.id);
      }
      setExerciseModalTarget(null);
      toast.success("Ejercicio creado y asignado con éxito");
    },
    onError: (error: Error) => {
      toast.error(error.message || 'Error al crear el ejercicio');
    }
  });

  // Array de Días
  const { fields: dayFields, append: appendDay, remove: removeDay } = useFieldArray({
    control,
    name: 'days',
  });

interface RawRoutineExercise {
  id?: number;
  exerciseId?: number;
  exercise?: { id: number };
  idExercise?: number;
  exerciseName?: string;
  sets: number;
  repetitions: number;
  weight?: number;
}

// 2. Cargar datos al abrir
useEffect(() => {
  const dataToLoad = fullRoutine || routine;

  if (isOpen && dataToLoad) {
    reset({
      id: dataToLoad.id,
      name: dataToLoad.name,
      goal: dataToLoad.goal,
      active: dataToLoad.active,
      days: dataToLoad.days?.map((day) => ({
        id: day.id,
        dayOrder: day.dayOrder,
        routineExercises: (day.routineExercises || (day as unknown as { exercises: RawRoutineExercise[] }).exercises || []).map((ex: RawRoutineExercise) => {
          let resolvedExerciseId = ex.exerciseId || ex.exercise?.id || ex.idExercise;

          if (!resolvedExerciseId && ex.exerciseName && exercisesList.length > 0) {
            const found = exercisesList.find((e) => e.name === ex.exerciseName);
            if (found) resolvedExerciseId = found.id;
          }

          return {
            id: ex.id,
            exerciseId: resolvedExerciseId || ex.id,
            sets: ex.sets || 0,
            repetitions: ex.repetitions || 0,
            weight: ex.weight || 0
          };
        }),
      })) || [],
    });
  }
}, [isOpen, fullRoutine, routine, reset, exercisesList]);

  // 3. Mutación para guardar
  const mutation = useMutation({
    mutationFn: (data: RoutineFormData) => {
      if (!routine?.id) throw new Error("ID de rutina no encontrado");
      
      const payload = {
        ...data,
        days: data.days?.map(day => ({
          id: day.id,
          dayOrder: day.dayOrder,
          exercises: (day.routineExercises || []).map(ex => ({
            idExercise: ex.exerciseId,
            sets: ex.sets,
            repetitions: ex.repetitions,
            weight: ex.weight || 0
          }))
        }))
      };

      return updateRoutine(routine.id, payload as unknown as Partial<Routine>);
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['routines'] });
      toast.success('Rutina actualizada correctamente');
      onClose();
    },
    onError: (error: Error) => {
      console.error(error);
      toast.error(error.message || 'Error al actualizar la rutina');
    },
  });

  const onSubmit = (data: RoutineFormData) => {
    mutation.mutate(data);
  };

  // 4. Mutación para eliminar
  const deleteMutation = useMutation({
    mutationFn: (id: number) => deleteRoutine(id),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['routines'] });
      toast.success('Rutina eliminada correctamente');
      onClose();
    },
    onError: (error: Error) => {
      console.error(error);
      // Mensaje amigable: si falla, probablemente es porque tiene datos vinculados
      toast.error('No se pudo eliminar. Si la rutina está asignada a alumnos, prueba desactivándola (Rutina Activa: No).');
    },
  });

  const handleDelete = () => {
    if (!routine?.id) return;
    setIsConfirmingDelete(false);
    deleteMutation.mutate(routine.id);
  };

  useEscapeKey(isOpen, onClose);

  if (!isOpen) return null;

  return ReactDOM.createPortal(
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-gray-900/60 backdrop-blur-sm p-4">
      <div className="bg-white w-full max-w-4xl rounded-3xl shadow-2xl flex flex-col max-h-[90vh]">
        
        {/* Header */}
        <div className="px-8 py-5 border-b border-gray-100 flex justify-between items-center bg-gray-50 rounded-t-3xl">
          <div>
            <h3 className="text-2xl font-bold text-gray-900">Editar Rutina</h3>
            <p className="text-gray-500 text-sm">Modifica la estructura y ejercicios</p>
          </div>
          <button onClick={onClose} className="min-h-11 min-w-11 flex items-center justify-center text-gray-400 hover:text-gray-600 rounded-full hover:bg-gray-200 transition-colors">
            <X size={24} />
          </button>
        </div>

        {/* Formulario Scrollable */}
        <form onSubmit={handleSubmit(onSubmit)} className="flex flex-col flex-1 overflow-hidden">
          <div className="p-8 overflow-y-auto space-y-8 flex-1">
            
            {/* Campos Principales */}
            <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
              <Input
                label="Nombre"
                {...register('name')}
                error={errors.name?.message}
              />
              <Input
                label="Objetivo"
                {...register('goal')}
                error={errors.goal?.message}
              />
              <label htmlFor="active" className="min-h-11 flex items-center gap-3 mt-2 cursor-pointer">
                <input
                  type="checkbox"
                  id="active"
                  {...register('active')}
                  className="w-5 h-5 text-blue-600 rounded focus:ring-blue-500 border-gray-300"
                />
                <span className="text-gray-700 font-medium">
                  Rutina Activa
                </span>
              </label>
            </div>

            <div className="border-t border-gray-100"></div>

            {/* Sección de Días */}
            <div>
              <div className="flex justify-between items-center mb-4">
                <h4 className="text-lg font-bold text-gray-800 flex items-center gap-2">
                  <span className="bg-blue-100 text-blue-600 p-1 rounded-lg"><Dumbbell size={18}/></span>
                  Días de Entrenamiento
                </h4>
                <Button
                  type="button"
                  variant="secondary"
                  size="sm"
                  onClick={() => appendDay({ dayOrder: dayFields.length + 1, routineExercises: [] })}
                  className="gap-2"
                >
                  <Plus size={16} /> Agregar Día
                </Button>
              </div>

              <div className="space-y-6">
                {dayFields.map((day, index) => {
                  // Verificamos si existe un ID real (de base de datos) para este día
                  const dayId = getValues(`days.${index}.id`);
                  return (
                  <div key={day.id} className="border border-gray-200 rounded-2xl p-5 bg-gray-50/50">
                    {dayId && <input type="hidden" {...register(`days.${index}.id`, { valueAsNumber: true })} />}
                    <div className="flex justify-between items-center mb-4">
                      <span className="font-bold text-blue-700 bg-blue-50 px-3 py-1 rounded-lg border border-blue-100">
                        Día {index + 1}
                      </span>
                      <button
                        type="button"
                        onClick={() => removeDay(index)}
                        className="min-h-11 min-w-11 flex items-center justify-center text-red-400 hover:text-red-600 hover:bg-red-50 rounded-full transition-colors"
                      >
                        <Trash2 size={18} />
                      </button>
                    </div>

                    <DayExercises 
                      nestIndex={index} 
                      control={control} 
                      register={register} 
                      exercisesList={exercisesList}
                      getValues={getValues}
                      onOpenExerciseModal={(k) => setExerciseModalTarget({ nestIndex: index, k })}
                    />
                  </div>
                  );
                })}
              </div>
            </div>
          </div>

          {/* Footer */}
          <div className="px-8 py-5 border-t border-gray-100 bg-gray-50 flex justify-between items-center rounded-b-3xl">
            {/* Botón Eliminar (Izquierda) */}
            <div>
              {routine?.id && (
                <button
                  type="button"
                  onClick={() => setIsConfirmingDelete(true)}
                  disabled={deleteMutation.isPending}
                  className="min-h-11 text-red-500 hover:text-red-700 text-sm font-medium flex items-center gap-2 px-2 rounded hover:bg-red-50 transition-colors"
                >
                  <Trash2 size={18} /> Eliminar Rutina
                </button>
              )}
            </div>

            {/* Botones de Acción (Derecha) */}
            <div className="flex gap-3">
              <Button type="button" variant="ghost" onClick={onClose}>Cancelar</Button>
              <Button type="submit" variant="primary" disabled={isSubmitting || mutation.isPending}>
                {mutation.isPending ? 'Guardando...' : 'Guardar Cambios'}
              </Button>
            </div>
          </div>
        </form>
      </div>
      <CreateExerciseModal 
        isOpen={!!exerciseModalTarget} 
        onClose={() => setExerciseModalTarget(null)} 
        onSave={(data) => createExerciseMutation.mutate(data)}
        isLoading={createExerciseMutation.isPending}
      />
      <ConfirmModal
        isOpen={isConfirmingDelete}
        onClose={() => setIsConfirmingDelete(false)}
        onConfirm={handleDelete}
        title="¿Eliminar esta rutina?"
        description="Se elimina de forma permanente."
        variant="danger"
      />
    </div>,
    document.body
  );
};

// Subcomponente para manejar la lista anidada de ejercicios
const DayExercises = ({ nestIndex, control, register, exercisesList, getValues, onOpenExerciseModal }: { nestIndex: number, control: Control<RoutineFormData>, register: UseFormRegister<RoutineFormData>, exercisesList: Exercise[], getValues: UseFormGetValues<RoutineFormData>, onOpenExerciseModal: (k: number) => void }) => {
  const { fields, append, remove, swap } = useFieldArray({
    control,
    name: `days.${nestIndex}.routineExercises`,
  });
  const sortedExercises = useMemo(() => sortByMuscleGroup(exercisesList), [exercisesList]);

  return (
    <div className="bg-white rounded-xl border border-gray-200 overflow-hidden">
      <div className="px-4 py-2 bg-gray-50 border-b border-gray-100 flex justify-between items-center">
        <span className="text-xs font-bold text-gray-500 uppercase">Ejercicios</span>
        <button
          type="button"
          onClick={() => append({ exerciseId: undefined as unknown as number, sets: 3, repetitions: 10, weight: 0 })}
          className="min-h-11 text-blue-600 hover:text-blue-700 text-xs font-bold flex items-center gap-1"
        >
          <Plus size={14} /> AGREGAR
        </button>
      </div>
      <div className="divide-y divide-gray-100">
        {fields.map((item, k) => {
          const exerciseId = getValues(`days.${nestIndex}.routineExercises.${k}.id`);
          return (
          <div key={item.id} className="p-3 flex flex-wrap gap-3 items-end">
            {exerciseId && <input type="hidden" {...register(`days.${nestIndex}.routineExercises.${k}.id`, { valueAsNumber: true })} />}
            <div className="flex-1 min-w-[180px]">
              <div className="flex gap-2 items-end">
                <Controller
                  control={control}
                  name={`days.${nestIndex}.routineExercises.${k}.exerciseId`}
                  render={({ field, fieldState }) => (
                    <SearchableSelect<Exercise>
                      label="Ejercicio"
                      placeholder="Buscar ejercicio..."
                      options={sortedExercises}
                      value={exercisesList.find((e) => e.id === field.value) ?? null}
                      onChange={(selected) => field.onChange(selected?.id)}
                      getLabel={(e) => e.name}
                      getKey={(e) => e.id}
                      getGroup={exerciseGroupLabel}
                      searchBy={matchesExercise}
                      error={fieldState.error?.message}
                    />
                  )}
                />
                <button
                  type="button"
                  onClick={() => onOpenExerciseModal(k)}
                  className="min-h-11 min-w-11 px-3 bg-blue-50 text-blue-600 font-bold rounded-lg border border-blue-200 hover:bg-blue-600 hover:text-white transition-colors flex items-center justify-center shrink-0"
                  title="Crear nuevo ejercicio"
                >
                  +
                </button>
              </div>
            </div>
            <div className="w-20">
              <label className="text-[10px] font-bold text-gray-400 uppercase mb-1 block">Series</label>
              <input type="number" {...register(`days.${nestIndex}.routineExercises.${k}.sets`, { valueAsNumber: true })} className="w-full min-h-11 px-2 border border-gray-200 rounded-lg text-sm text-center" />
            </div>
            <div className="w-20">
              <label className="text-[10px] font-bold text-gray-400 uppercase mb-1 block">Reps</label>
              <input type="number" {...register(`days.${nestIndex}.routineExercises.${k}.repetitions`, { valueAsNumber: true })} className="w-full min-h-11 px-2 border border-gray-200 rounded-lg text-sm text-center" />
            </div>
            
            <div className="flex flex-col gap-1 mb-1 border-l border-gray-100 pl-2">
              <button
                type="button"
                onClick={() => swap(k, k - 1)}
                disabled={k === 0}
                className="min-h-11 min-w-11 flex items-center justify-center text-gray-400 hover:text-blue-500 disabled:opacity-30 transition-colors"
                title="Subir"
              >
                <ChevronUp size={16} />
              </button>
              <button
                type="button"
                onClick={() => swap(k, k + 1)}
                disabled={k === fields.length - 1}
                className="min-h-11 min-w-11 flex items-center justify-center text-gray-400 hover:text-blue-500 disabled:opacity-30 transition-colors"
                title="Bajar"
              >
                <ChevronDown size={16} />
              </button>
            </div>

            <button type="button" onClick={() => remove(k)} className="min-h-11 min-w-11 flex items-center justify-center text-gray-400 hover:text-red-500 transition-colors" title="Eliminar"><Trash2 size={18} /></button>
          </div>
          );
        })}
        {fields.length === 0 && <div className="p-4 text-center text-xs text-gray-400 italic">Sin ejercicios asignados</div>}
      </div>
    </div>
  );
};

export default EditRoutineModal;