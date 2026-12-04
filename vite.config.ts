import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import path from 'path';
import {defineConfig, loadEnv} from 'vite';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  // O navegador continua chamando /api; o Vite encaminha cada rota ao microsserviço responsável.
  const service = (name: string, port: number) => ({ target: env[`${name}_SERVICE_URL`] || `http://localhost:${port}`, changeOrigin: true });
  const usuarios = service('USUARIOS', 8081);
  const proxy = {
    '/api/auth': usuarios,
    '/api/clientes': usuarios,
    '/api/hoteis': service('HOTEIS', 8082),
    '/api/voos': service('VOOS', 8083),
    '/api/reservas': service('RESERVAS', 8084),
  };
  return {
    plugins: [react(), tailwindcss()],
    resolve: {
      alias: {
        '@': path.resolve(__dirname, './src'),
      },
    },
    server: {
      proxy,
      strictPort: true,
      hmr: process.env.DISABLE_HMR !== 'true',
      watch: process.env.DISABLE_HMR === 'true' ? null : {},
    },
    preview: { proxy },
  };
});
