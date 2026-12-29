// Granice warstw z .claude/rules/frontend-architecture.md są tu błędem, a nie ostrzeżeniem.

import js from '@eslint/js'
import boundaries from 'eslint-plugin-boundaries'
import reactHooks from 'eslint-plugin-react-hooks'
import { defineConfig } from 'eslint/config'
import tseslint from 'typescript-eslint'

const element = (type, captured) => ({ element: captured ? { type, captured } : { type } })

export default defineConfig(
  { ignores: ['dist/**'] },
  js.configs.recommended,
  tseslint.configs.recommended,
  reactHooks.configs.flat.recommended,
  {
    files: ['src/**/*.{ts,tsx}'],
    plugins: { boundaries },
    settings: {
      'boundaries/include': ['src/**/*.{ts,tsx}'],
      // bez resolvera alias @/ się nie rozwiąże i cała reguła granic zamilknie
      'import/resolver': { typescript: { project: './tsconfig.json' } },
      'boundaries/elements': [
        { type: 'registry', pattern: 'src/registry/**' },
        { type: 'shell', pattern: 'src/shell/**' },
        { type: 'shared', pattern: 'src/shared/**' },
        { type: 'feature', pattern: 'src/features/*', capture: ['domain'] },
        { type: 'root', pattern: 'src/*.{ts,tsx}', partialMatch: false },
      ],
    },
    rules: {
      '@typescript-eslint/no-explicit-any': 'error',
      '@typescript-eslint/ban-ts-comment': [
        'error',
        { 'ts-ignore': true, 'ts-expect-error': 'allow-with-description' },
      ],
      'boundaries/dependencies': [
        'error',
        {
          default: 'disallow',
          policies: [
            {
              from: [element('shell')],
              allow: [
                { to: element('shared') },
                { to: element('registry') },
                { to: element('shell') },
              ],
            },
            { from: [element('shared')], allow: [{ to: element('shared') }] },
            {
              from: [element('feature')],
              allow: [
                { to: element('shared') },
                { to: element('feature', { domain: '{{from.domain}}' }) },
              ],
            },
            {
              from: [element('registry')],
              allow: [{ to: element('feature') }, { to: element('shared') }],
            },
            {
              from: [element('root')],
              allow: [{ to: element('shell') }, { to: element('shared') }],
            },
          ],
        },
      ],
    },
  },
)
