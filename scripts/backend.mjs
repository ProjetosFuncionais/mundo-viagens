import { spawn, spawnSync } from 'node:child_process';
import { createWriteStream, readFileSync } from 'node:fs';
import { createInterface } from 'node:readline';
import { fileURLToPath } from 'node:url';

// Cada microsserviço roda em sua própria porta. O serviço de reservas consome os outros três.
const SERVICES = [
  { name: 'usuarios', port: 8081, color: 36 },
  { name: 'hoteis', port: 8082, color: 33 },
  { name: 'voos', port: 8083, color: 35 },
  { name: 'reservas', port: 8084, color: 32 },
];
const E2E_PORT_OFFSET = 10000; // 18081..18084, para não conflitar com `npm run api:dev`.

const mode = process.argv[2];
const withFrontend = process.argv.includes('--frontend');
if (!['dev', 'test', 'package', 'e2e'].includes(mode)) throw new Error('Use dev, test, package ou e2e.');

const backendDir = fileURLToPath(new URL('../backend/', import.meta.url));
const rootDir = fileURLToPath(new URL('../', import.meta.url));
const windows = process.platform === 'win32';
const systemMaven = spawnSync(windows ? 'mvn.cmd' : 'mvn', ['--version'], { stdio: 'ignore', shell: windows });
const maven = systemMaven.status === 0 ? (windows ? 'mvn.cmd' : 'mvn') : (windows ? 'mvnw.cmd' : './mvnw');
// DEBUG is used by some editors; Spring interprets it as verbose logging,
// which can include request bodies and credentials.
const baseEnv = { ...process.env, DEBUG: 'false' };
const children = new Set();
let stopping = false;

function run(command, args, options = {}) {
  return new Promise(resolve => {
    const child = spawn(command, args, { cwd: backendDir, stdio: 'inherit', shell: windows, env: baseEnv, ...options });
    child.on('error', error => { console.error(`Não foi possível iniciar ${command}: ${error.message}`); resolve(1); });
    child.on('exit', code => resolve(code ?? 1));
  });
}
function prefixed(child, label, color) {
  const tag = process.stdout.isTTY ? `\x1b[${color}m[${label}]\x1b[0m` : `[${label}]`;
  for (const stream of [child.stdout, child.stderr]) {
    createInterface({ input: stream }).on('line', line => console.log(`${tag} ${line}`));
  }
}
function start(label, command, args, { color = 37, cwd = backendDir, env = baseEnv, log } = {}) {
  const child = spawn(command, args, { cwd, env, shell: windows, stdio: ['ignore', 'pipe', 'pipe'] });
  children.add(child);
  if (log) { child.stdout.pipe(log); child.stderr.pipe(log); } else prefixed(child, label, color);
  child.on('error', error => { console.error(`[${label}] não foi possível iniciar: ${error.message}`); stopAll(1); });
  child.on('exit', code => {
    children.delete(child);
    if (!stopping) { console.error(`[${label}] encerrou (código ${code}). Encerrando os demais serviços.`); stopAll(code || 1); }
  });
  return child;
}
function stopAll(code = 0) {
  stopping = true;
  process.exitCode = code;
  for (const child of children) child.kill('SIGTERM');
}
for (const signal of ['SIGINT', 'SIGTERM']) process.on(signal, () => stopAll(0));

async function waitForPorts(ports, timeoutMs) {
  const deadline = Date.now() + timeoutMs;
  for (const port of ports) {
    for (;;) {
      if (stopping) throw new Error('Um serviço encerrou durante a inicialização.');
      try { await fetch(`http://127.0.0.1:${port}/`, { signal: AbortSignal.timeout(1000) }); break; }
      catch { if (Date.now() > deadline) throw new Error(`Porta ${port} não respondeu a tempo.`); }
      await new Promise(resolve => setTimeout(resolve, 500));
    }
  }
}

function checkDevEnv() {
  const missing = ['DB_URL', 'DB_USERNAME', 'DB_PASSWORD', 'JWT_SECRET', 'INTERNAL_TOKEN'].filter(key => !process.env[key]);
  if (missing.length) {
    console.error(`Preencha ${missing.join(', ')} no arquivo .env da raiz (copie .env.example ou rode npm run setup).`);
    process.exit(1);
  }
  if (!process.env.DB_URL.startsWith('jdbc:postgresql://') || /SEU_HOST|SEU_PROJECT_REF/.test(process.env.DB_URL + process.env.DB_USERNAME)) {
    console.error('Configure DB_URL e DB_USERNAME com a conexão PostgreSQL do seu projeto Supabase.');
    process.exit(1);
  }
  for (const key of ['JWT_SECRET', 'INTERNAL_TOKEN']) {
    if (Buffer.byteLength(process.env[key]) < 32) {
      console.error(`${key} deve ter pelo menos 32 bytes. Gere com: openssl rand -hex 32`);
      process.exit(1);
    }
  }
}

if (mode === 'test' || mode === 'package') {
  process.exitCode = await run(maven, ['-B', mode]);
} else if (mode === 'dev') {
  checkDevEnv();
  console.log('Compilando os microsserviços...');
  const built = await run(maven, ['-B', '-q', 'package', '-DskipTests']);
  if (built !== 0) process.exit(built);
  for (const { name, port, color } of SERVICES) {
    const portVar = `${name.toUpperCase()}_PORT`;
    const env = { ...baseEnv, [portVar]: process.env[portVar] || String(port) };
    start(name, 'java', ['-jar', `${name}-service/target/${name}-service.jar`], { color, env });
  }
  if (withFrontend) start('frontend', windows ? 'npm.cmd' : 'npm', ['run', 'dev'], { cwd: rootDir, color: 34 });
  console.log(SERVICES.map(s => `${s.name}: http://localhost:${s.port}`).join(' | ') + (withFrontend ? ' | frontend: http://localhost:3000' : ''));
} else {
  // e2e: os 4 serviços reais conversando por HTTP, com H2 em memória (perfil test) em vez do Supabase.
  console.log('Compilando os microsserviços e os recursos de teste...');
  const built = await run(maven, ['-B', '-q', 'test-compile']);
  if (built !== 0) process.exit(built);
  const urls = Object.fromEntries(SERVICES.map(s => [`${s.name.toUpperCase()}_SERVICE_URL`, `http://127.0.0.1:${s.port + E2E_PORT_OFFSET}`]));
  const logs = [];
  for (const { name, port } of SERVICES) {
    const logFile = `${backendDir}${name}-service/target/e2e.log`;
    logs.push({ name, logFile });
    const env = { ...baseEnv, ...urls, [`${name.toUpperCase()}_PORT`]: String(port + E2E_PORT_OFFSET) };
    const profiles = name === 'usuarios' ? 'test,e2e' : 'test';
    start(name, maven, ['-B', '-q', '-f', `${name}-service/pom.xml`, 'spring-boot:test-run',
      `-Dspring-boot.run.profiles=${profiles}`], { env, log: createWriteStream(logFile) });
  }
  let code = 1;
  try {
    console.log('Aguardando os serviços nas portas 18081-18084...');
    await waitForPorts(SERVICES.map(s => s.port + E2E_PORT_OFFSET), 180_000);
    code = await run(process.execPath, ['--import', 'tsx', '--test', 'tests/e2e/*.test.ts'], { cwd: rootDir, env: { ...baseEnv, ...urls } });
  } catch (error) {
    console.error(error.message);
  }
  if (code !== 0) {
    for (const { name, logFile } of logs) {
      const lines = readFileSync(logFile, 'utf8').trim().split('\n').slice(-15);
      console.error(`\n--- últimas linhas de ${name}-service (${logFile}) ---\n${lines.join('\n')}`);
    }
  }
  stopAll(code);
}
