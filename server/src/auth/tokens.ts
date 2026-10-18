// Password hashing (bcrypt) and login tokens (JWT, valid 90 days).
import bcrypt from 'bcryptjs'
import jwt from 'jsonwebtoken'

const TOKEN_DAYS = 90

export const hashPassword = (password: string) => bcrypt.hash(password, 12)
export const checkPassword = (password: string, hash: string) => bcrypt.compare(password, hash)

export interface TokenClaims {
  /** User id. */
  sub: string
  /** Must match users.token_version, so bumping it logs out every device. */
  ver: number
}

export function signToken(claims: TokenClaims, secret: string): string {
  return jwt.sign(claims, secret, { algorithm: 'HS256', expiresIn: `${TOKEN_DAYS}d` })
}

/** Returns the claims, or null when the token is missing, broken, or expired. */
export function readToken(token: string, secret: string): TokenClaims | null {
  try {
    const p = jwt.verify(token, secret, { algorithms: ['HS256'] })
    if (typeof p === 'object' && typeof p.sub === 'string' && typeof p.ver === 'number') {
      return { sub: p.sub, ver: p.ver }
    }
    return null
  } catch {
    return null
  }
}
