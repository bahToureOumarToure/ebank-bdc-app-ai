import { Pipe, PipeTransform } from '@angular/core';

@Pipe({
  name: 'money',
  standalone: true,
})
export class MoneyPipe implements PipeTransform {
  transform(amount: number | null | undefined, currency = 'MAD'): string {
    if (amount === null || amount === undefined || Number.isNaN(amount)) {
      return `0,00 ${currency}`;
    }
    const formatted = new Intl.NumberFormat('fr-FR', {
      minimumFractionDigits: 2,
      maximumFractionDigits: 2,
    }).format(amount);
    return `${formatted} ${currency}`;
  }
}
