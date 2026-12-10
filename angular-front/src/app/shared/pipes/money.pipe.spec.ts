import { MoneyPipe } from './money.pipe';

describe('MoneyPipe', () => {
  const pipe = new MoneyPipe();

  it('formats amounts using French number conventions and default MAD currency', () => {
    const formatted = pipe.transform(1250.5).replace(/[\u00a0\u202f]/g, ' ');
    expect(formatted).toBe('1 250,50 MAD');
  });

  it('supports custom currencies and handles null/undefined cleanly', () => {
    expect(pipe.transform(null, 'EUR')).toBe('0,00 EUR');
    expect(pipe.transform(undefined)).toBe('0,00 MAD');
    expect(pipe.transform(Number.NaN, 'USD')).toBe('0,00 USD');
  });
});
