import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// En desarrollo, el front corre en :5173 y el backend en :8080. Para evitar CORS
// (el backend no lo tiene configurado) usamos el proxy de Vite: toda llamada a /api
// se reenvía al backend. En producción se sirve tras el mismo origen o se configura CORS.
// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
      },
    },
  },
})
