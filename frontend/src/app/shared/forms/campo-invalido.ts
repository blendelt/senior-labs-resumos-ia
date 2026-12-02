import { AbstractControl } from '@angular/forms';

/** Mostra o erro só depois que o usuário mexeu no campo (ou tentou salvar). */
export function campoInvalido(controle: AbstractControl): boolean {
  return controle.invalid && (controle.touched || controle.dirty);
}
