import { defineConfig } from 'vite';

// base './' para que los recursos carguen desde file:// (Electron) y desde el WebView (Capacitor).
export default defineConfig({
  base: './',
  build: {
    outDir: 'dist',
    target: 'es2022',
    chunkSizeWarningLimit: 2000,
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes('node_modules/three')) return 'three';
          if (id.includes('node_modules/@anthropic-ai')) return 'anthropic';
        }
      }
    }
  },
  server: { host: true, port: 5173 }
});
