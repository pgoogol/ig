import { defineConfig } from 'vitest/config'

export default defineConfig({
  build: {
    // nazwę pliku wskazuje manifest, więc nie może mieć w sobie skrótu treści
    rolldownOptions: {
      input: ['options.html', 'src/background.ts'],
      output: { entryFileNames: '[name].js' },
    },
    minify: false,
    modulePreload: false,
  },
  test: { environment: 'jsdom' },
})
