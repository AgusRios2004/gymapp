// @vitest-environment node
import { ESLint } from 'eslint';
import { describe, expect, it } from 'vitest';

const frontendRoot = decodeURIComponent(new URL('../..', import.meta.url).pathname);

async function lintErrors(eslint: ESLint, code: string) {
  const [result] = await eslint.lintText(code, { filePath: `${frontendRoot}src/dialogo-viejo.ts` });
  return result.messages.filter((m) => m.severity === 2);
}

// Spec 0017 (DES-15, DES-16): la regla de lint es lo que impide que vuelvan los diálogos nativos del navegador.
describe('regla de lint contra alert(), confirm() y prompt()', () => {
  it('AC-0017-15: alert, window.confirm y confirm dan error, y src/ queda sin errores de lint', async () => {
    const eslint = new ESLint({ cwd: frontendRoot });

    for (const code of [
      "export const f = () => alert('hola');\n",
      "export const f = () => window.confirm('¿seguro?');\n",
      "export const f = () => confirm('¿seguro?');\n",
    ]) {
      const errors = await lintErrors(eslint, code);
      expect(errors.some((m) => m.ruleId === 'no-alert'), code).toBe(true);
    }

    const results = await eslint.lintFiles(['src']);
    expect(results.reduce((total, r) => total + r.errorCount, 0)).toBe(0);
  }, 60_000);
});
