const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

function fixture() {
  const handlers = {};
  let quitCalls = 0;
  const app = {
    requestSingleInstanceLock: () => true,
    whenReady: () => ({ then() {} }),
    on: (name, fn) => { handlers[name] = fn; },
    quit: () => { quitCalls++; }
  };
  const context = {
    require: name => name === 'electron'
      ? { app, BrowserWindow: class {}, dialog: {} }
      : require(name),
    clearTimeout,
    __dirname: path.resolve(__dirname, '..')
  };
  vm.runInNewContext(fs.readFileSync(path.join(__dirname, '../main.js'), 'utf8') +
    '\nglobalThis.setBackendForTest = value => { backend = value; };', context);
  return { context, handlers, quits: () => quitCalls };
}

test('quit waits for its backend close before quitting Electron', () => {
  const f = fixture();
  let close, kills = 0, prevented = 0;
  f.context.setBackendForTest({ exitCode: null, signalCode: null,
    once: (name, fn) => { assert.equal(name, 'close'); close = fn; },
    kill: () => { kills++; }
  });
  f.handlers['before-quit']({ preventDefault: () => { prevented++; } });
  assert.equal(prevented, 1);
  assert.equal(kills, 1);
  assert.equal(f.quits(), 0);
  close();
  assert.equal(f.quits(), 1);
  f.handlers['before-quit']({ preventDefault: () => { prevented++; } });
  assert.equal(prevented, 1);
});

test('quit proceeds directly when backend already exited', () => {
  const f = fixture();
  f.context.setBackendForTest({ exitCode: 0, signalCode: null });
  f.handlers['before-quit']({ preventDefault: () => assert.fail('unexpected wait') });
});
