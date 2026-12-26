import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

const backend = process.env.FORMS_AI_API_URL ?? 'http://localhost:5000';
const apiPaths = ['/auth', '/conversations', '/drafts', '/integrations', '/google-forms', '/sheets', '/health'];
const proxy = Object.fromEntries(
  apiPaths.map((path) => [path, { target: backend, changeOrigin: false, xfwd: true }]),
);

export default defineConfig({
  plugins: [react()],
  server: { port: 3000, strictPort: true, proxy },
  preview: { port: 3000, strictPort: true, proxy },
});
