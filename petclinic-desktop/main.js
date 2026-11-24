const { app, BrowserWindow, dialog } = require('electron');
const { spawn } = require('node:child_process');
const fs = require('node:fs');
const path = require('node:path');

let backend;
let window;
let startupTimer;
let quitting = false;

const singleInstance = app.requestSingleInstanceLock();

if (!singleInstance) {
  app.quit();
} else {
  app.on('second-instance', () => {
    if (window) {
      if (window.isMinimized()) window.restore();
      window.focus();
    }
  });

  app.whenReady().then(start);
}

function fail(message) {
  if (quitting) return;
  dialog.showErrorBox('宠物诊所启动失败', message);
  app.quit();
}

function start() {
  const resources = app.isPackaged
    ? process.resourcesPath
    : __dirname;

  const java = path.join(resources, 'runtime', 'bin', 'java.exe');
  const jar = path.join(resources, 'backend', 'petclinic.jar');

  // 用户数据与安装目录分开，升级时不覆盖。
  const dataDir = path.join(app.getPath('userData'), 'data');
  fs.mkdirSync(dataDir, { recursive: true });

  const database = path.join(dataDir, 'petclinic.sqlite')
    .replaceAll('\\', '/');

  // 仅首次运行导入随安装包携带的数据，绝不覆盖已有数据库。
  const seed = path.join(resources, 'backend', 'seed.sqlite');
  if (!fs.existsSync(database) && fs.existsSync(seed)) {
    fs.copyFileSync(seed, database, fs.constants.COPYFILE_EXCL);
  }

  const log = fs.createWriteStream(
    path.join(dataDir, 'backend.log'),
    { flags: 'a' }
  );

  backend = spawn(java, [
    '-Xmx256m',
    '-XX:+UseSerialGC',
    '-XX:ActiveProcessorCount=2',
    '-Dspring.devtools.restart.enabled=false',
    '-jar', jar,
    '--server.address=127.0.0.1',
    '--server.port=0',
    '--spring.profiles.active=sqlite',
    '--clinic.demo.enabled=false',
    `--spring.datasource.url=jdbc:sqlite:${database}?foreign_keys=on&busy_timeout=10000&journal_mode=WAL&date_class=TEXT&date_string_format=yyyy-MM-dd HH:mm:ss.SSS`
  ], {
    cwd: dataDir,
    windowsHide: true,
    stdio: ['ignore', 'pipe', 'pipe']
  });

  // 由系统分配端口，避免与原来的8081冲突。
  let output = '';
  let opening = false;

  backend.stdout.on('data', chunk => {
    log.write(chunk);
    output = (output + chunk.toString()).slice(-20000);

    const match = output.match(/Tomcat started on port (\d+)/);

    if (match && !opening) {
      opening = true;
      openWhenReady(Number(match[1]));
    }
  });

  backend.stderr.on('data', chunk => log.write(chunk));

  backend.on('error', error => fail(error.message));

  backend.on('exit', code => {
    log.end();
    if (!quitting) {
      fail(`后端已停止，退出码：${code}\n日志目录：${dataDir}`);
    }
  });

  startupTimer = setTimeout(() => {
    fail(`启动超时，请检查：${dataDir}\\backend.log`);
  }, 90000);
}

async function openWhenReady(port) {
  const url = `http://127.0.0.1:${port}`;

  for (let attempt = 0; attempt < 90 && !quitting; attempt++) {
    try {
      const response = await fetch(`${url}/login`, {
        signal: AbortSignal.timeout(1000)
      });

      if (response.ok) {
        clearTimeout(startupTimer);

        window = new BrowserWindow({
          width: 1440,
          height: 960,
          minWidth: 1000,
          minHeight: 700,
          title: '宠物诊所管理系统',
          autoHideMenuBar: true,
          webPreferences: {
            nodeIntegration: false,
            contextIsolation: true,
            sandbox: true
          }
        });

        window.webContents.setWindowOpenHandler(() => ({
          action: 'deny'
        }));

        window.webContents.on('will-navigate', (event, target) => {
          if (new URL(target).origin !== url) event.preventDefault();
        });

        await window.loadURL(url);
        return;
      }
    } catch {
      // 后端尚未准备好，稍后再检查。
    }

    await new Promise(resolve => setTimeout(resolve, 500));
  }
}

app.on('window-all-closed', () => app.quit());

app.on('before-quit', event => {
  if (quitting) return;
  quitting = true;
  clearTimeout(startupTimer);

  // 等待本程序的Java进程真正释放文件，避免升级时运行环境仍被占用。
  if (backend && backend.exitCode === null && backend.signalCode === null) {
    event.preventDefault();
    backend.once('close', () => app.quit());
    backend.kill();
  }
});
