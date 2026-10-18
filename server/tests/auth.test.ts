// Tests for register, login, and token checks.
import { describe, expect, it } from 'vitest'
import request from 'supertest'
import { register, setup } from './helpers.js'

describe('auth', () => {
  it('registers, then logs in with the same password', async () => {
    const { app } = await setup()
    const reg = await request(app).post('/auth/register').send({ email: 'Me@Example.com ', password: 'correct horse' })
    expect(reg.status).toBe(201)
    expect(reg.body.user.email).toBe('me@example.com')
    expect(reg.body.user.settings.unlock_time).toBe('07:00')

    const login = await request(app).post('/auth/login').send({ email: 'me@example.com', password: 'correct horse' })
    expect(login.status).toBe(200)
    expect(login.body.token).toBeTypeOf('string')
  })

  it('refuses a wrong password and an unknown email with the same answer', async () => {
    const { app } = await setup()
    await register(app)
    const wrong = await request(app).post('/auth/login').send({ email: 'me@example.com', password: 'wrong password' })
    const unknown = await request(app).post('/auth/login').send({ email: 'nobody@example.com', password: 'whatever1' })
    expect(wrong.status).toBe(401)
    expect(unknown.status).toBe(401)
    expect(wrong.body).toEqual(unknown.body)
  })

  it('refuses a duplicate email', async () => {
    const { app } = await setup()
    await register(app)
    const again = await request(app).post('/auth/register').send({ email: 'me@example.com', password: 'another one' })
    expect(again.status).toBe(409)
  })

  it('refuses short passwords and bad emails', async () => {
    const { app } = await setup()
    expect((await request(app).post('/auth/register').send({ email: 'me@example.com', password: 'short' })).status).toBe(400)
    expect((await request(app).post('/auth/register').send({ email: 'not-an-email', password: 'long enough' })).status).toBe(400)
  })

  it('refuses registration when it is turned off', async () => {
    const { app } = await setup({ allowRegistration: false })
    const res = await request(app).post('/auth/register').send({ email: 'me@example.com', password: 'correct horse' })
    expect(res.status).toBe(403)
  })

  it('blocks /sync without a valid token', async () => {
    const { app } = await setup()
    expect((await request(app).get('/sync')).status).toBe(401)
    expect((await request(app).get('/sync').set('Authorization', 'Bearer nonsense')).status).toBe(401)
  })

  it('logs out every device when token_version is bumped', async () => {
    const { app, db } = await setup()
    const { token, userId } = await register(app)
    expect((await request(app).get('/sync').set('Authorization', `Bearer ${token}`)).status).toBe(200)
    await db.updateTable('users').set({ token_version: 1 }).where('id', '=', userId).execute()
    expect((await request(app).get('/sync').set('Authorization', `Bearer ${token}`)).status).toBe(401)
  })
})
