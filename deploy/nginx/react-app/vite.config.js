import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    proxy: {
      '/api': {
        target: 'https://minamartciel.duckdns.org',
        changeOrigin: true,
      },
      '/health': {
        target: 'https://minamartciel.duckdns.org',
        changeOrigin: true,
      },
    },
  },
  build: {
    outDir: '../html',
    emptyOutDir: true,
  },
});
