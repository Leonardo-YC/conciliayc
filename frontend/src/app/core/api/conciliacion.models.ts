export type TipoResultado =
  | 'COINCIDENTE'
  | 'DISCREPANTE'
  | 'SOLO_A'
  | 'SOLO_B'
  | 'AMBIGUA_A'
  | 'AMBIGUA_B'
  | 'INVALIDO_A'
  | 'INVALIDO_B';

export type ConteosResultado = Record<TipoResultado, number>;

export interface CrearConciliacionResponse {
  id: number;
  versionReglas: string;
  filasA: number;
  filasB: number;
  totalResultados: number;
  conteos: ConteosResultado;
}

export interface DetalleConciliacionResponse extends CrearConciliacionResponse {
  creadaEn: string;
  nombreA: string;
  nombreB: string;
  hashA: string;
  hashB: string;
}

export interface RegistroResponse {
  numeroLinea: number;
  fechaRegistro: string | null;
  unidades: number | null;
  estado: string | null;
  codigoError?: string;
  textoOriginal?: string;
}

export interface ResultadoConciliacionResponse {
  tipo: TipoResultado;
  referenciaEnvio: string | null;
  filaA: number | null;
  filaB: number | null;
  camposDiferentes: string[] | null;
  a: RegistroResponse | null;
  b: RegistroResponse | null;
  motivo: string | null;
}

export interface PaginaResultadosResponse {
  items: ResultadoConciliacionResponse[];
  pagina: number;
  tamanio: number;
  totalElementos: number;
  totalPaginas: number;
}

export interface OpcionesResultados {
  estado?: TipoResultado;
  pagina?: number;
  tamanio?: number;
}

export interface ApiErrorResponse {
  codigo: string;
  mensaje: string;
  fecha: string;
  traceId: string;
  detalles: unknown[];
}
