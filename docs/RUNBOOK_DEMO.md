# Runbook — demo pública y bases nuevas

> Spec [0019](../specs/0019-datos-de-prueba-solo-en-la-demo.md). Cómo se cargan los datos de prueba, cómo se regenera la demo y cómo se arranca una base real sin datos inventados.

## Regla

Los datos de prueba (`DataLoader` + `HeavyDataLoader`) **solo** se cargan si se cumplen las tres:

1. `app.seed.enabled=true` está puesto a mano (sin la propiedad, no corren).
2. `APP_SEED_PASSWORD` tiene valor (si está vacía, el backend no arranca y lo dice).
3. La base no tiene ninguna persona (si hay una sola, no se carga nada).

Todas las cuentas de prueba (admin, profesores y alumnos) usan la contraseña de `APP_SEED_PASSWORD`. El admin de prueba es `admin@gymapp.com`.

**Un backend de un gimnasio real nunca lleva `app.seed.enabled=true`.**

## Variables de la demo (Render)

| Variable | Valor |
|:---|:---|
| `APP_SEED_ENABLED` | `true` (Spring la lee como `app.seed.enabled`) |
| `APP_SEED_PASSWORD` | la contraseña de la demo, la que se comparte con quien la quiera probar |
| `JWT_SECRET` | igual que hoy |

## ⚠️ Paso de una sola vez: rotar las contraseñas de la demo actual

La base de la demo se creó con contraseñas fijas que están en el historial público del repo. Como la base no está vacía, el seed no vuelve a correr y esas contraseñas siguen vigentes. Hay dos formas de cambiarlas:

- **Regenerar la demo** (sección siguiente). Es lo más simple y deja todas las cuentas con `APP_SEED_PASSWORD`.
- **Cambiarlas en la base,** sin perder los datos:

  ```bash
  # Hash BCrypt de la contraseña nueva (Spring acepta los prefijos $2a, $2b y $2y)
  htpasswd -bnBC 10 "" 'LA-CONTRASEÑA-NUEVA' | tr -d ':\n'; echo
  ```

  ```sql
  UPDATE person SET password = '<hash>';
  ```

## Regenerar la demo desde cero

1. Hacer un backup si hay algo que interese conservar.
2. Borrar las tablas de la base de la demo (o crear una base nueva y apuntar `DB_URL` a ella).
3. Redeployar con las variables de arriba. Al arrancar sobre la base vacía, Flyway crea el esquema (spec 0021) y el seed carga la demo.

## Base nueva de un gimnasio real

Sin seed, la base arranca vacía y nadie puede entrar. Hasta que exista el alta de gimnasio (spec de multi-gimnasio), el primer admin se crea a mano:

```sql
-- 1. Hash de la contraseña: ver el comando htpasswd de arriba.
INSERT INTO person (name, last_name, dni, phone, email, password)
VALUES ('Nombre', 'Apellido', '12345678', '1100000000', 'admin@gimnasio.com', '<hash>');

INSERT INTO administrator (id) VALUES (LAST_INSERT_ID());
```

Desde ahí, el admin da de alta a los profesores desde **Personal** y carga los planes desde **Planes**.
