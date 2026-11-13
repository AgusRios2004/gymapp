import { MUSCLE_GROUPS } from '../types/schema.type';
import { normalizeSearch } from './search';

interface ExerciseLike {
  name: string;
  muscleGroup?: string;
}

const groupRank = (group?: string): number => {
  const index = (MUSCLE_GROUPS as readonly string[]).indexOf(group ?? '');
  return index === -1 ? MUSCLE_GROUPS.length : index;
};

/** Ejercicios agrupados en el orden de `MUSCLE_GROUPS`; los grupos que no están en la lista van al final. */
export function sortByMuscleGroup<T extends ExerciseLike>(exercises: T[]): T[] {
  return [...exercises].sort((a, b) => {
    const byRank = groupRank(a.muscleGroup) - groupRank(b.muscleGroup);
    // Fuera de la lista, los grupos distintos se juntan por nombre; dentro de un grupo se conserva el orden de llegada.
    return byRank !== 0 ? byRank : (a.muscleGroup ?? '').localeCompare(b.muscleGroup ?? '', 'es');
  });
}

/** Busca por nombre del ejercicio o por el de su grupo, sin distinguir mayúsculas ni tildes. */
export function matchesExercise(exercise: ExerciseLike, query: string): boolean {
  const needle = normalizeSearch(query);
  return (
    normalizeSearch(exercise.name).includes(needle) ||
    normalizeSearch(exercise.muscleGroup ?? '').includes(needle)
  );
}

export const exerciseGroupLabel = (exercise: ExerciseLike): string => exercise.muscleGroup || 'Otros';
