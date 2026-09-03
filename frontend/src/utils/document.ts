/**
 * Valida CPF (11 dígitos) e CNPJ (14 dígitos) pelo dígito verificador padrão
 * da Receita Federal. Espelha `CpfCnpjValidator` do backend — mantém as duas
 * pontas coerentes, mas o backend é quem tem a palavra final (é chamado de
 * novo no service). Aceita o valor formatado ou só os dígitos.
 */
export function isValidCpfCnpj(value: string): boolean {
  const digits = value.replace(/\D/g, '')
  if (digits.length === 11) return isValidCpf(digits)
  if (digits.length === 14) return isValidCnpj(digits)
  return false
}

function isValidCpf(d: string): boolean {
  if (allSameDigit(d)) return false
  const check1 = calcCheckDigit(d, 9, [10, 9, 8, 7, 6, 5, 4, 3, 2])
  if (check1 !== Number(d[9])) return false
  const check2 = calcCheckDigit(d, 10, [11, 10, 9, 8, 7, 6, 5, 4, 3, 2])
  return check2 === Number(d[10])
}

function isValidCnpj(d: string): boolean {
  if (allSameDigit(d)) return false
  const check1 = calcCheckDigit(d, 12, [5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2])
  if (check1 !== Number(d[12])) return false
  const check2 = calcCheckDigit(d, 13, [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2])
  return check2 === Number(d[13])
}

function calcCheckDigit(digits: string, length: number, weights: number[]): number {
  let sum = 0
  for (let i = 0; i < length; i++) {
    sum += Number(digits[i]) * weights[i]
  }
  const remainder = sum % 11
  return remainder < 2 ? 0 : 11 - remainder
}

function allSameDigit(digits: string): boolean {
  return new Set(digits.split('')).size === 1
}
