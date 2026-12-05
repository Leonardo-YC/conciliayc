import { filasVistaPrevia } from './demo';
import { validarConfiguracion } from '../../core/api/api-config';
describe('B5 recursos y configuración explícita', () => {
  it('preserva la fecha imposible y las unidades del estado pendiente, sin normalizar', () => {
    expect(filasVistaPrevia('referencia_envio,fecha_registro,unidades,estado\nENV-0006,2026-02-30,12,ENTREGADO\nENV-0007,2026-11-26,3,PENDIENTE\n')).toEqual([
      ['ENV-0006','2026-02-30','12','ENTREGADO'],['ENV-0007','2026-11-26','3','PENDIENTE']]);
  });
  it('no admite cabecera inesperada ni filas estructuralmente alteradas', () => {
    expect(() => filasVistaPrevia('otra\nENV-0001')).toThrow();
    expect(() => filasVistaPrevia('referencia_envio,fecha_registro,unidades,estado\nENV-0001')).toThrow();
  });
  it('la modalidad pública no admite localhost ni URL vacía', () => {
    expect(validarConfiguracion('publica','/api/v1')).toBe('/api/v1');
    expect(() => validarConfiguracion('publica','http://127.0.0.1:8080/api/v1')).toThrow();
    expect(() => validarConfiguracion('publica','')).toThrow();
    expect(validarConfiguracion('local','http://127.0.0.1:8080/api/v1')).toContain('127.0.0.1');
  });
});
