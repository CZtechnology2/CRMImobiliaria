import path from 'node:path'
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  resolve: {
    alias: {
      '@': path.resolve(__dirname, './src'),
    },
  },
  server: {
    host: true,
    port: 5173,
    // Bind mount do Windows para o container Docker não propaga eventos de
    // inotify de forma confiável — sem polling, o Vite nunca detecta as
    // alterações e serve o bundle antigo indefinidamente (confirmado: edições
    // em src/ não refletiam no navegador mesmo após salvar).
    watch: {
      usePolling: true,
      interval: 300,
    },
  },
})
