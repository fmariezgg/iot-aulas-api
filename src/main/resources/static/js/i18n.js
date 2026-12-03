// Spanish labels for the enums and error codes the API returns. The API speaks English; the UI never shows it raw.

export const ROLES = { ADMIN: 'Administrador', TEACHER: 'Docente', TECHNICIAN: 'Técnico', STUDENT: 'Estudiante' };
export const DEVICE_TYPES = {
  TEMPERATURE: 'Temperatura', HUMIDITY: 'Humedad', OCCUPANCY: 'Ocupación', LIGHT: 'Luz', ACTUATOR: 'Actuador', CAMERA: 'Cámara',
};
export const DEVICE_STATUS = { ONLINE: 'En línea', OFFLINE: 'Sin conexión', MAINTENANCE: 'Mantenimiento', RETIRED: 'Retirado' };
export const COMMAND_STATUS = { PENDING: 'Pendiente', SENT: 'Enviado', ACKNOWLEDGED: 'Confirmado', FAILED: 'Fallido' };
export const REQUEST_STATUS = { OPEN: 'Abierta', IN_PROGRESS: 'En curso', RESOLVED: 'Resuelta', CLOSED: 'Cerrada' };
export const PRIORITY = { LOW: 'Baja', MEDIUM: 'Media', HIGH: 'Alta', URGENT: 'Urgente' };
export const SEVERITY = PRIORITY;
export const OPERATORS = { GT: 'Mayor que', GTE: 'Mayor o igual que', LT: 'Menor que', LTE: 'Menor o igual que' };
export const OPERATOR_SYMBOL = { GT: '>', GTE: '≥', LT: '<', LTE: '≤' };
export const DAYS = {
  MONDAY: 'Lunes', TUESDAY: 'Martes', WEDNESDAY: 'Miércoles', THURSDAY: 'Jueves', FRIDAY: 'Viernes',
  SATURDAY: 'Sábado', SUNDAY: 'Domingo',
};
export const ENTITY_TYPES = {
  app_user: 'Usuario', device: 'Dispositivo', command: 'Comando', schedule: 'Horario',
  maintenance_request: 'Mantenimiento', alert: 'Alerta', alert_rule: 'Regla de alerta',
};
export const ACTIONS = {
  USER_CREATED: 'Usuario creado', USER_ACTIVATED: 'Usuario activado', USER_DEACTIVATED: 'Usuario desactivado',
  SCHEDULE_CREATED: 'Horario creado', SCHEDULE_DELETED: 'Horario eliminado',
  MAINTENANCE_CREATED: 'Solicitud creada', MAINTENANCE_STATUS_CHANGED: 'Estado de solicitud cambiado',
  MAINTENANCE_ASSIGNED: 'Técnico asignado', COMMAND_ISSUED: 'Comando emitido', COMMAND_SENT: 'Comando enviado',
  COMMAND_ACKNOWLEDGED: 'Comando confirmado', COMMAND_FAILED: 'Comando fallido',
  ALERT_RULE_CREATED: 'Regla creada', ALERT_RULE_ENABLED: 'Regla activada', ALERT_RULE_DISABLED: 'Regla desactivada',
  ALERT_TRIGGERED: 'Alerta disparada', ALERT_ACKNOWLEDGED: 'Alerta reconocida', ALERT_RESOLVED: 'Alerta resuelta',
  DEVICE_STATUS_CHANGED: 'Estado de dispositivo cambiado',
};

export const label = (dict, key) => dict[key] ?? key;

// Stable error codes sent by the API (ProblemDetail.code) -> Spanish messages.
const ERROR_CODES = {
  TEACHER_REQUIRED: 'El docente debe ser un usuario activo con rol Docente.',
  TECHNICIAN_REQUIRED: 'El técnico debe ser un usuario activo con rol Técnico.',
  USER_INACTIVE: 'El usuario elegido no está activo.',
  INVALID_TIME_RANGE: 'La hora de fin debe ser posterior a la de inicio.',
  DEVICE_NOT_IN_CLASSROOM: 'El dispositivo no pertenece al aula elegida.',
  DEVICE_RETIRED: 'No se pueden enviar comandos a un dispositivo retirado.',
  DEVICE_NOT_ACTUATOR: 'Solo los actuadores reciben comandos.',
  INVALID_PAYLOAD: 'Los parámetros deben ser un objeto JSON, por ejemplo {"temperature": 22}.',
  INVALID_TRANSITION: 'Ese cambio de estado no es válido desde el estado actual.',
  ERROR_MESSAGE_REQUIRED: 'Indica el motivo del fallo.',
  UNKNOWN_METRIC: 'La métrica no existe en el catálogo.',
  ALREADY_ACKNOWLEDGED: 'La alerta ya fue reconocida.',
  ALREADY_RESOLVED: 'La alerta ya fue resuelta.',
  CONFLICT: 'Ya existe un registro igual o que se solapa con este (por ejemplo, un nombre repetido o un horario ocupado).',
  NOT_FOUND: 'No se encontró el recurso. Puede haber sido eliminado.',
};

const FIELDS = {
  name: 'Nombre', address: 'Dirección', code: 'Código', floor: 'Piso', capacity: 'Capacidad', email: 'Correo',
  password: 'Contraseña', role: 'Rol', title: 'Título', description: 'Descripción', classroomId: 'Aula',
  deviceId: 'Dispositivo', teacherId: 'Docente', dayOfWeek: 'Día', startTime: 'Hora de inicio',
  endTime: 'Hora de fin', metric: 'Métrica', value: 'Valor', operator: 'Condición', threshold: 'Umbral',
  type: 'Tipo', createdBy: 'Usuario', issuedBy: 'Usuario', status: 'Estado', mqttTopic: 'Tópico MQTT', unit: 'Unidad',
  courseName: 'Asignatura', technicianId: 'Técnico', errorMessage: 'Motivo', userId: 'Usuario',
};

// Bean Validation messages are English templates; translate the common shapes, fall back to the raw text.
function translateFieldMessage(msg) {
  let m;
  if ((m = msg.match(/^(\w+) is required$/))) return 'es obligatorio';
  if ((m = msg.match(/must have at most (\d+) characters/))) return `admite como máximo ${m[1]} caracteres`;
  if ((m = msg.match(/must have between (\d+) and (\d+) characters/))) return `debe tener entre ${m[1]} y ${m[2]} caracteres`;
  if (/must be a valid address/.test(msg)) return 'no es un correo válido';
  if ((m = msg.match(/must be (\d+) or greater/))) return `debe ser ${m[1]} o mayor`;
  if (/must be greater than 0|must be positive/.test(msg)) return 'debe ser mayor que 0';
  return msg;
}

/** Turns an ApiError (or any error) into { message, details[] } in Spanish. */
export function describeError(err) {
  if (!err || err.status === undefined) {
    return { message: 'No se pudo conectar con el servidor. Comprueba que la aplicación esté en ejecución.', details: [] };
  }
  const { status, code, detail, errors } = err;
  if (code === 'VALIDATION' && errors) {
    return {
      message: 'Revisa los datos del formulario:',
      details: Object.entries(errors).map(([f, m]) => `${FIELDS[f] ?? f}: ${translateFieldMessage(m)}`),
    };
  }
  if (code === 'VALIDATION' || (status === 400 && !code)) return { message: 'La solicitud no es válida. Revisa los datos.', details: [] };
  if (code && ERROR_CODES[code]) return { message: ERROR_CODES[code], details: [] };
  if (status === 400 && detail) return { message: detail, details: [] };
  if (status >= 500) return { message: 'Ocurrió un error en el servidor. Inténtalo de nuevo.', details: [] };
  return { message: detail || 'No se pudo completar la acción.', details: [] };
}
