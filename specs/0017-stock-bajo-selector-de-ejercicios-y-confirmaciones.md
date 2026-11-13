---
id: 0017
titulo: Umbral único de stock bajo, selector de ejercicios con buscador y confirmaciones con el modal del design system
estado: implementada      # draft | propuesta | aprobada | implementada | archivada
autor_humano: Agustín
fecha: 12/11/2026
adrs_relacionados: [ADR-0001, ADR-0002]
---

## Objetivo

Cerrar los tres hallazgos de experiencia y diseño de la QA Sesión 02 que quedan en el frontend, para que la Capa 1 llegue a la QA Sesión 03 sin pendientes conocidos:

- **BUG-23:** el KPI "Stock bajo" del Dashboard cuenta `stock < 5` y el Inventario marca en rojo `stock <= 5`. Un producto con 5 unidades está en rojo y no suma al KPI.
- **BUG-24:** el selector de ejercicio al armar una rutina es un `<select>` plano, sin grupos ni buscador, con más de 10 opciones. Rompe la regla global "selects con +10 opciones → `SearchableSelect`". La página Ejercicios ya agrupa por grupo muscular (T-27).
- **DES-15:** desactivar un alumno y borrar un producto confirman con el `window.confirm` del navegador, no con `ConfirmModal` (DES-05, T-18).

Registrados en la [bitácora de QA](../docs/notes/BITACORA_QA.md) → "Sesión 02". Los `alert()` (DES-16) van en la [spec 0016](./0016-status-de-reglas-login-y-avisos-sin-alert.md).

## Restricciones

- Light mode, marca `emerald-600`, amber solo como warning ([ADR-0001](../docs/adr/), [ADR-0002](../docs/adr/), `docs/DESIGN_SYSTEM.md`).
- `ConfirmModal` y `SearchableSelect` ya existen: se reutilizan. `SearchableSelect` se extiende sin romper a quien ya lo usa (pagos, tienda, asistencia, asignar rutina): sus tests de la [spec 0005](./0005-searchable-select.md) siguen en verde sin tocarlos.
- El contrato con el backend no cambia: `lowStockCount` sigue llamándose así, y crear o editar una rutina sigue mandando `idExercise` por ejercicio.
- La confirmación de desactivar un alumno conserva lo que fijó la [spec 0004](./0004-activar-desactivar-cliente.md): nombra al alumno, avisa que pierde la clase, y reactivar no pide confirmación. Sus tests (`AC-0004-08`, `AC-0004-13`) espiaban `window.confirm`: pasan a manejar el modal. El criterio de la 0004 no cambia.
- Sin librerías nuevas.

## Comportamiento esperado

### A. Stock bajo (BUG-23)

1. Un producto tiene **stock bajo cuando le quedan 5 unidades o menos** (`stock <= 5`). Es la misma regla en el KPI del Dashboard y en el Inventario.
2. El KPI "Stock bajo" dice la regla en su descripción: `Productos con 5 unidades o menos`.
3. En el Inventario, la fila de un producto con stock bajo muestra el número en rojo con un ícono que se anuncia como "Stock bajo". Con 6 o más, no.

### B. Selector de ejercicio (BUG-24)

4. `SearchableSelect` acepta una función opcional que dice a qué grupo pertenece cada opción. Con ella, la lista muestra un encabezado por grupo y debajo sus opciones. Los encabezados no se pueden elegir, no cuentan como opciones y el teclado los saltea.
5. Al buscar, los grupos que se quedan sin opciones no muestran su encabezado.
6. En "Nueva rutina" y en "Editar rutina", el selector de ejercicio de cada fila es ese buscador, con el label "Ejercicio":
   - agrupa por grupo muscular, en el orden de `MUSCLE_GROUPS` (el mismo de la página Ejercicios); los grupos que no están en esa lista van al final;
   - busca por nombre del ejercicio o por nombre del grupo, sin distinguir mayúsculas ni tildes;
   - al editar, muestra el ejercicio que la fila ya tenía.
7. Guardar sin elegir ejercicio en una fila sigue mostrando "Debes seleccionar un ejercicio".
8. El botón "+" para crear un ejercicio al vuelo sigue funcionando y deja el ejercicio nuevo elegido en la fila.

### C. Confirmaciones (DES-15)

9. Ninguna pantalla usa `window.confirm`. Las seis confirmaciones que hoy lo usan pasan a `ConfirmModal`:

| Pantalla | Acción | Título | Variante |
|:---|:---|:---|:---|
| Alumnos | Desactivar un alumno | `¿Desactivar a <nombre> <apellido>?` — descripción: `Se le va a quitar la clase asignada.` | warning |
| Tienda → Inventario | Borrar un producto | `¿Eliminar <producto>?` | danger |
| Planes | Borrar un plan | `¿Eliminar el plan <tipo>?` | danger |
| Personal | Dar de baja o reactivar un profesor | `¿Dar de baja a <nombre>?` / `¿Reactivar a <nombre>?` | warning |
| Editar rutina | Borrar la rutina | `¿Eliminar esta rutina?` — descripción: `Se elimina de forma permanente.` | danger |
| Alta/edición de alumno | Cerrar el formulario | `¿Cerrar sin guardar?` — descripción: `Se perderán los datos no guardados.` | warning |

10. Confirmar ejecuta la acción; cancelar, cerrar con la X o con Escape no hace nada y deja todo como estaba.
11. Una regla de lint impide que vuelvan `alert()`, `confirm()` o `prompt()` a `gym-frontend/src`.

## Casos de borde

- **Stock 0 y negativo:** cuentan como stock bajo (son `<= 5`). El badge "Sin Stock" no cambia.
- **Stock exactamente 5 y 6:** 5 es bajo, 6 no. Es el caso que la QA encontró.
- **Sin productos:** el KPI vale 0 y el banner de alerta no aparece, como hoy.
- **Lista de ejercicios vacía o cargando:** el buscador muestra "Sin resultados".
- **Ejercicio con un grupo muscular fuera de `MUSCLE_GROUPS`** (datos viejos): aparece, en un grupo al final.
- **Mismo ejercicio en dos filas:** se permite, como hoy.
- **Borrar el texto del buscador:** la fila queda sin ejercicio y no se puede guardar (punto 7).
- **Rutina editada cuyo ejercicio ya no existe:** la fila queda sin ejercicio elegido, como hoy con el `<select>`.
- **Doble clic en confirmar:** mientras la acción está en curso el botón queda deshabilitado (`isLoading` de `ConfirmModal`) donde hay una mutación a la vista.
- **Escape con dos modales abiertos** (confirmación sobre el formulario de alumno o sobre "Editar rutina"): cierra solo la confirmación, por la pila de `useEscapeKey`.
- **Clic en el fondo de la confirmación de cierre del alumno:** cancela; no vuelve a abrir la pregunta.
- **Falla el backend al confirmar:** cada pantalla muestra el error como hoy; el modal se cierra.
- **Concurrente, servicio externo caído, reinicio a mitad de operación:** no hay estado nuevo. El umbral se evalúa en cada lectura.

## Criterios de aceptación

| ID | Criterio | Test |
|:---|:---|:---|
| AC-0017-01 | Con tres productos de stock 4, 5 y 6, `DashboardService.getDashboardStats()` devuelve `lowStockCount` 2. |  |
| AC-0017-02 | En el Inventario, la fila de un producto con stock 5 tiene un ícono con nombre accesible "Stock bajo" y la de uno con stock 6 no. |  |
| AC-0017-03 | El KPI "Stock Bajo" del Dashboard muestra la descripción `Productos con 5 unidades o menos`. |  |
| AC-0017-04 | `SearchableSelect` con `getGroup` muestra un encabezado por grupo en el orden en que llegan las opciones, cada opción debajo del suyo; los encabezados no tienen `role="option"` y la cantidad de opciones es la de la lista. |  |
| AC-0017-05 | Con `getGroup`, al escribir un texto que solo coincide con opciones de un grupo, los encabezados de los otros grupos no están; `ArrowDown` + `Enter` elige la primera opción visible. |  |
| AC-0017-06 | En "Nueva rutina", cada fila de ejercicio tiene un combobox "Ejercicio" y ningún `<select>`. Al abrirlo, los encabezados salen en el orden de `MUSCLE_GROUPS`; escribir "pecho" deja solo los ejercicios de Pecho; elegir uno y crear la rutina llama a `createRoutine` con ese `idExercise`. |  |
| AC-0017-07 | En "Nueva rutina", crear con una fila sin ejercicio elegido no llama a `createRoutine` y muestra "Debes seleccionar un ejercicio". |  |
| AC-0017-08 | En "Editar rutina", el combobox "Ejercicio" de una fila muestra el nombre del ejercicio que ya tenía; elegir otro y guardar llama a `updateRoutine` con el `idExercise` nuevo. |  |
| AC-0017-09 | En Alumnos, tocar el interruptor de un alumno activo abre un diálogo que nombra al alumno y menciona la clase; confirmar llama a `setClientStatus(id, false)`; cancelar no lo llama; `window.confirm` no se llama. Reactivar un inactivo llama directo, sin diálogo. |  |
| AC-0017-10 | En el Inventario, tocar el botón de borrar un producto abre un diálogo con su nombre; confirmar llama a `deleteProduct` con su id; cancelar no lo llama; `window.confirm` no se llama. |  |
| AC-0017-11 | En Planes, borrar un plan abre un diálogo con su nombre; confirmar llama a `deleteMonthlyType` con su id; cancelar no. |  |
| AC-0017-12 | En Personal, tocar el botón de baja de un profesor activo abre un diálogo "¿Dar de baja a <nombre>?"; confirmar llama a `deleteProfessor` con su id; cancelar no. |  |
| AC-0017-13 | En "Editar rutina", "Eliminar Rutina" abre un diálogo; confirmar llama a `deleteRoutine` con el id; cancelar no. |  |
| AC-0017-14 | En el formulario de alumno, la X abre el diálogo "¿Cerrar sin guardar?"; confirmar llama a `onClose`; cancelar no lo llama y el formulario sigue abierto con lo escrito. |  |
| AC-0017-15 | ESLint da error en un archivo de `src` que llama a `alert(...)`, `window.confirm(...)` o `confirm(...)`, y `src/` completo queda sin errores de lint. |  |

## Fuera de alcance

- **Umbral de stock configurable o por producto.** Hoy es un número fijo. Hacerlo editable es una feature, no un bug.
- **Que el frontend reciba el umbral del backend.** El 5 queda escrito una vez en cada lado (una constante en el back, una en el front). Unirlos exige cambiar el DTO del dashboard.
- **Los otros `<select>` planos** (`ClientsPage`, `PaymentsPage`, `AssignRoutineModal`, `ClientNutritionTab`, `CreateExerciseModal`): tienen pocas opciones fijas o ya se revisaron en T-17.
- **Preguntar al cerrar el formulario de alumno solo si hay cambios.** Hoy pregunta siempre, aunque no se haya escrito nada. Se conserva: cambiarlo es otra decisión de UX.
- **Mostrar el `message` del backend cuando falla el borrado** de un producto, un plan o una rutina (anotado en la spec 0016).
- **Los colores `blue-*` y `gray-*`** de los modales de rutina, Tienda, Personal y Planes: no son la marca (`emerald`), pero T-21 solo cubrió fondos oscuros y amber. Se anota como hallazgo.
- **Refactor de `ExercisesPage`** para compartir el helper de agrupado: funciona y no es parte del bug.

## Notas de handoff

**Qué se asumió:**

- **El umbral correcto es `<= 5`.** Ni `docs/prd/PRD_REFACTOR.md` ni `PRD_ENTRENADOR.md` ni el sprint definen un número: el PRD solo pide que el KPI exista. En el código hay dos reglas (`countByStockLessThan(5)` en el back, `stock <= 5` en el front) y ninguna constante. Se eligió la del Inventario porque es la que el admin ya ve en rojo.
- BUG-24 nombra "Nueva rutina", pero "Editar rutina" tiene el mismo `<select>` con la misma lista. Se arreglan los dos: dejar uno sería el mismo hallazgo en la QA Sesión 03.
- DES-15 nombra dos confirmaciones (alumno y producto). Hay seis `confirm` en `src`. Se reemplazan los seis, porque el pedido es que no quede ninguno.
- `SearchableSelect` no ordena: muestra los grupos en el orden en que llegan las opciones. Quien lo usa las pasa ordenadas (un helper para ejercicios).

**Decisiones de aprobación (12/11/2026):**

Agustín pidió el 12/11/2026 terminar el proyecto sin más consultas. La spec pasa a `aprobada` con estas decisiones tomadas por el agente, **a revisar por Agustín**:

1. Stock bajo = `stock <= 5` (**a confirmar**: no había un valor declarado).
2. La descripción del KPI pasa de "Productos con stock crítico" a "Productos con 5 unidades o menos".
3. "Editar rutina" entra en BUG-24.
4. Las seis confirmaciones entran en DES-15, con los títulos y variantes de la tabla C.
5. El formulario de alumno sigue preguntando siempre al cerrar.
6. La regla de lint es `no-alert` de ESLint (cubre `alert`, `confirm` y `prompt`).

**Qué es lo más probable que salga mal:**

- **La lista del buscador dentro del modal de rutina.** El desplegable es `absolute` dentro de un contenedor con scroll: en la última fila puede obligar a scrollear. No se probó en el navegador.
- **"Editar rutina" usa React Hook Form con `register` sobre el `<select>`.** Pasa a `Controller`. El riesgo es que una fila nueva quede con `exerciseId` 0 y pase la validación: el test de la fila sin ejercicio está en "Nueva rutina"; en "Editar" se cuida con el valor `undefined`.
- **Clics que atraviesan portales.** `ConfirmModal` se monta con un portal, pero los eventos de React suben por el árbol de componentes: si queda dentro del fondo clickeable del formulario de alumno, cancelar la pregunta la vuelve a abrir. Va fuera de ese `div`.
- **Los tests de la spec 0004** que espiaban `window.confirm` hay que reescribirlos contra el modal, no borrarlos.
