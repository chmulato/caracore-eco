import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  base: './',
  plugins: [react()],
  build: {
    target: 'es2015',
    cssTarget: 'chrome69'
  },
  server: {
    host: '0.0.0.0',
    port: 8100,
    strictPort: true
  }
});
