// Proceso principal de Electron para la edición de Windows de PlantaSigma 3D.
const { app, BrowserWindow, session, Menu, shell } = require('electron');
const path = require('path');

// Tarjetas gráficas antiguas o de gama baja (GT 710/730/1030, Intel HD) suelen estar en la
// lista de bloqueo de Chromium y caerían a render por software. Las habilitamos.
app.commandLine.appendSwitch('ignore-gpu-blocklist');
app.commandLine.appendSwitch('enable-gpu-rasterization');
app.commandLine.appendSwitch('force_high_performance_gpu');
// Hasta 8 GB de heap para proyectos grandes (equipos con 16-32 GB de RAM).
app.commandLine.appendSwitch('js-flags', '--max-old-space-size=8192');

function createWindow() {
  const win = new BrowserWindow({
    width: 1600,
    height: 950,
    minWidth: 1100,
    minHeight: 700,
    backgroundColor: '#0f1419',
    title: 'PlantaSigma 3D',
    icon: path.join(__dirname, '..', 'build', 'icon.png'),
    autoHideMenuBar: true,
    webPreferences: {
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      spellcheck: false,
      backgroundThrottling: false
    }
  });

  // Micrófono para dictado por voz.
  session.defaultSession.setPermissionRequestHandler((_wc, permission, callback) => {
    callback(['media', 'microphone', 'audioCapture', 'clipboard-sanitized-write', 'fullscreen'].includes(permission));
  });

  // Enlaces externos en el navegador del sistema.
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https?:/i.test(url)) shell.openExternal(url);
    return { action: 'deny' };
  });

  win.loadFile(path.join(__dirname, '..', 'dist', 'index.html'));
  win.once('ready-to-show', () => win.maximize());
}

Menu.setApplicationMenu(null);
app.whenReady().then(() => {
  createWindow();
  app.on('activate', () => { if (BrowserWindow.getAllWindows().length === 0) createWindow(); });
});
app.on('window-all-closed', () => { if (process.platform !== 'darwin') app.quit(); });
