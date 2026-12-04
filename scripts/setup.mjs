import { readFileSync, writeFileSync, appendFileSync } from 'node:fs';
import { randomBytes } from 'node:crypto';

const target = new URL('../.env', import.meta.url);
const template = readFileSync(new URL('../.env.example', import.meta.url), 'utf8');
const SECRETS = ['JWT_SECRET', 'INTERNAL_TOKEN'];
const secret = () => randomBytes(32).toString('hex');
try {
  const content = SECRETS.reduce((text, key) => text.replace(new RegExp(`^${key}=$`, 'm'), `${key}=${secret()}`), template);
  writeFileSync(target, content, { flag: 'wx', mode: 0o600 });
  console.log('.env criado com JWT_SECRET e INTERNAL_TOKEN exclusivos. Preencha DB_URL, DB_USERNAME e DB_PASSWORD com os dados do Supabase.');
} catch (error) {
  if (error.code !== 'EEXIST') throw error;
  // Preserva o .env existente e apenas acrescenta segredos que ainda não existem.
  const current = readFileSync(target, 'utf8');
  const missing = SECRETS.filter(key => !new RegExp(`^${key}=.+`, 'm').test(current));
  if (missing.length) {
    const withoutEmpty = missing.reduce((text, key) => text.replace(new RegExp(`^${key}=\\s*$\\n?`, 'm'), ''), current);
    writeFileSync(target, withoutEmpty.replace(/\n?$/, '\n') + missing.map(key => `${key}=${secret()}`).join('\n') + '\n');
    console.log(`.env existente preservado; adicionado: ${missing.join(', ')}.`);
  } else {
    console.log('.env já existe e foi preservado. Confira as variáveis necessárias em .env.example.');
  }
}
