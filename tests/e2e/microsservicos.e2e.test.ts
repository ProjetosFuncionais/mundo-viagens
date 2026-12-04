// Executado por `npm run api:e2e`, que sobe os 4 microsserviços com H2 em memória.
import { test } from 'node:test';
import assert from 'node:assert/strict';

const url = {
  usuarios: process.env.USUARIOS_SERVICE_URL ?? 'http://127.0.0.1:18081',
  hoteis: process.env.HOTEIS_SERVICE_URL ?? 'http://127.0.0.1:18082',
  voos: process.env.VOOS_SERVICE_URL ?? 'http://127.0.0.1:18083',
  reservas: process.env.RESERVAS_SERVICE_URL ?? 'http://127.0.0.1:18084',
};
type Service = keyof typeof url;

async function call(service: Service, path: string, { method = 'GET', token, body }: { method?: string; token?: string; body?: unknown } = {}) {
  const headers: Record<string, string> = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const response = await fetch(`${url[service]}${path}`, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await response.text();
  return { status: response.status, body: text ? JSON.parse(text) : null };
}
async function expectStatus(promise: ReturnType<typeof call>, status: number) {
  const response = await promise;
  assert.equal(response.status, status, JSON.stringify(response.body));
  return response.body;
}
const unique = Date.now() % 1e9;
let cpf = 0;
async function register(name: string) {
  const body = await expectStatus(call('usuarios', '/api/auth/register', { method: 'POST', body: {
    nome: name, cpf: String(unique * 100 + cpf++).padStart(11, '0'), email: `${name}.${unique}@example.com`, password: 'Senha123!',
  } }), 201);
  return { id: body.user.id as string, token: body.token as string };
}
async function seats(flightId: string) {
  return (await expectStatus(call('voos', `/api/voos/${flightId}`), 200)).assentosDisponiveis as number;
}

test('reserva atravessa usuários, voos e hotéis, com compensação e bloqueio após cancelamentos', async () => {
  const admin = await expectStatus(call('usuarios', '/api/auth/login', { method: 'POST', body: { email: 'dona@e2e.test', password: 'Admin123!' } }), 200);
  const client = await register('cliente');

  // hoteis-service consulta a role no usuarios-service.
  const hotelInput = { nome: 'Hotel Copacabana', cidade: 'Rio de Janeiro', precoDiaria: 100, quartosTotais: 5 };
  await expectStatus(call('hoteis', '/api/hoteis', { method: 'POST', token: client.token, body: hotelInput }), 403);
  const hotel = await expectStatus(call('hoteis', '/api/hoteis', { method: 'POST', token: admin.token, body: hotelInput }), 201);
  const miami = await expectStatus(call('hoteis', '/api/hoteis', { method: 'POST', token: admin.token, body: { ...hotelInput, cidade: 'Miami' } }), 201);

  const [flight] = await expectStatus(call('voos', '/api/voos?origem=sao%20paulo&destino=rio'), 200);
  const before = await seats(flight.id);

  // reservas-service ocupa o assento (voos) e o quarto (hotéis).
  const booking = await expectStatus(call('reservas', '/api/reservas', { method: 'POST', token: client.token,
    body: { flightId: flight.id, hotelId: hotel.id, paymentMethod: 'cartao' } }), 201);
  assert.equal(booking.total, 650);
  assert.equal(booking.hotelDetails.nome, 'Hotel Copacabana');
  assert.equal(booking.status, 'confirmada');
  assert.equal(await seats(flight.id), before - 1);
  await expectStatus(call('hoteis', `/api/hoteis/${hotel.id}`, { method: 'DELETE', token: admin.token }), 409);

  // Hotel fora do destino: erro do hoteis-service repassado e assento devolvido ao voos-service.
  const wrongCity = await expectStatus(call('reservas', '/api/reservas', { method: 'POST', token: client.token,
    body: { flightId: flight.id, hotelId: miami.id, paymentMethod: 'cartao' } }), 400);
  assert.equal(wrongCity.message, 'Hotel deve estar no destino do voo');
  assert.equal(await seats(flight.id), before - 1);
  await expectStatus(call('reservas', '/api/reservas', { method: 'POST', token: client.token,
    body: { flightId: 'FL-001_2000-01-01', hotelId: null, paymentMethod: 'cartao' } }), 409);

  // Cancelar libera o assento no voos-service.
  await expectStatus(call('reservas', `/api/reservas/${booking.id}/cancelar`, { method: 'POST', token: client.token }), 200);
  assert.equal(await seats(flight.id), before);

  // Terceiro cancelamento em 30 dias: reservas-service bloqueia o usuário no usuarios-service.
  for (let i = 0; i < 2; i++) {
    const next = await expectStatus(call('reservas', '/api/reservas', { method: 'POST', token: client.token,
      body: { flightId: flight.id, hotelId: null, paymentMethod: 'boleto' } }), 201);
    await expectStatus(call('reservas', `/api/reservas/${next.id}/cancelar`, { method: 'POST', token: client.token }), 200);
  }
  assert.equal((await expectStatus(call('usuarios', '/api/auth/me', { token: client.token }), 200)).bloqueado, true);
  await expectStatus(call('reservas', '/api/reservas', { method: 'POST', token: client.token,
    body: { flightId: flight.id, hotelId: null, paymentMethod: 'boleto' } }), 403);
  assert.equal((await expectStatus(call('reservas', '/api/reservas/minhas', { token: client.token }), 200)).length, 3);

  // A agência desbloqueia no usuarios-service e o reservas-service volta a aceitar.
  await expectStatus(call('reservas', '/api/reservas', { token: client.token }), 403);
  assert.equal((await expectStatus(call('reservas', '/api/reservas', { token: admin.token }), 200)).length, 3);
  await expectStatus(call('usuarios', `/api/clientes/${client.id}/bloqueio`, { method: 'PATCH', token: admin.token, body: { bloqueado: false } }), 200);
  await expectStatus(call('reservas', '/api/reservas', { method: 'POST', token: client.token,
    body: { flightId: flight.id, hotelId: null, paymentMethod: 'boleto' } }), 201);
});

test('rotas internas não aceitam chamadas sem o token entre serviços', async () => {
  const client = await register('intruso');
  const id = '00000000-0000-0000-0000-000000000001';
  await expectStatus(call('voos', `/internal/voos/FL-001_2030-01-01/assentos`, { method: 'POST', body: { reservaId: id } }), 401);
  await expectStatus(call('hoteis', `/internal/ocupacoes/${id}/cancelar`, { method: 'POST', token: client.token }), 403);
  await expectStatus(call('usuarios', `/internal/usuarios/${client.id}/bloqueio`, { method: 'PUT', token: client.token, body: { bloqueado: true } }), 403);
  assert.equal((await expectStatus(call('usuarios', '/api/auth/me', { token: client.token }), 200)).bloqueado, false);
});
