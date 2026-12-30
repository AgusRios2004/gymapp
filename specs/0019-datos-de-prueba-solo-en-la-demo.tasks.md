# Tareas — 0019 — Datos de prueba solo en la demo y sin contraseñas fijas en el código

Spec: [`0019-datos-de-prueba-solo-en-la-demo.md`](./0019-datos-de-prueba-solo-en-la-demo.md)

El tamaño es relativo (S/M), no horas. Todo es backend. Los tests levantan el contexto sobre H2 (como el resto) y prenden el seed con `@TestPropertySource` donde haga falta.

En todas: test rojo primero, con el AC-ID en el nombre.

---

## T1 — Seed apagado por defecto y solo sobre una base vacía

**Toca:** `config/DataLoader.java`, `config/HeavyDataLoader.java`, `src/test/java/.../config/SeedGuardTest.java` (nuevo)
**Depende de:** ninguna
**Tamaño:** S
**Cubre:** AC-0019-01, 03

- `matchIfMissing = false` en los dos.
- La condición de "base vacía" es `personRepository.count() == 0`, y la evalúa un solo lugar. El orden entre los dos loaders hoy depende de Spring: fijarlo con `@Order`, o mejor dejar que `DataLoader` llame a `HeavyDataLoader` y sacarle a este su `CommandLineRunner`.
- Borrar el bloque `FORCE_RESEED`.

---

## T2 — Contraseña desde `APP_SEED_PASSWORD`, todo o nada

**Toca:** `config/DataLoader.java`, `config/HeavyDataLoader.java`, `src/test/java/.../config/SeedPasswordTest.java` (nuevo)
**Depende de:** T1
**Tamaño:** M
**Cubre:** AC-0019-02, 04, 05, 06

- La contraseña entra como `@Value("${APP_SEED_PASSWORD:}")` y se valida al principio de `run`: si está vacía, `IllegalStateException` con el nombre de la variable.
- Se borra el `catch (Exception)` que se traga los errores: una falla del seed tiene que tumbar el arranque.
- El seed completo corre en una sola transacción. Para AC-0019-05, el test reemplaza un repositorio por un spy (`@MockitoSpyBean`) que tira a mitad del seed.
- AC-0019-06 es un test que recorre `src/main/` y busca los literales.

---

## T3 — Runbook de la demo

**Toca:** `docs/RUNBOOK_DEMO.md` (nuevo), `docs/SITEMAP.md`
**Depende de:** T2
**Tamaño:** S
**Cubre:** — (documentación; los AC están en T1 y T2)

- Variables de la demo: `app.seed.enabled=true`, `APP_SEED_PASSWORD`.
- Cómo regenerar la demo: vaciar la base a mano y redeployar.
- **Paso de una sola vez:** rotar las contraseñas de las cuentas de la demo actual (SQL con el hash BCrypt nuevo, o borrar la base y regenerarla).
- Cómo crear el primer admin de una base vacía sin seed, hasta que exista el alta de gimnasio.
