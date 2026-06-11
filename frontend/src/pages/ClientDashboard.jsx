import { useEffect, useState } from 'react';
import { gql } from '@apollo/client';
import { useMutation, useQuery } from '@apollo/client/react';
import { useNavigate } from 'react-router-dom';
import { getSession, clearSession } from '../utils/session';
import '../App.css';

const OBTENER_USUARIO = gql`
  query ObtenerUsuarioPorId($id: ID!, $usuarioEmail: String!) {
    obtenerUsuarioPorId(id: $id, usuarioEmail: $usuarioEmail) {
      id
      nombre
      apellido
      email
      rol
      activo
      createdAt
    }
  }
`;

const OBTENER_CLIENTE = gql`
  query ObtenerClientePorUsuarioId($usuarioId: ID!) {
    obtenerClientePorUsuarioId(usuarioId: $usuarioId) {
      id
      codigoCliente
      direccion
      telefono
      documentoIdentidad
      createdAt
    }
  }
`;

const OBTENER_CUENTA_CLIENTE = gql`
  query GetCuentaByCliente($clienteId: Int!) {
    getCuentaByClienteId(clienteId: $clienteId) {
      cuentaId
      saldo
      movimientos {
        movimientoId
        fecha
        monto
      }
      pagos {
        pagoId
        facturaId
        fechaPago
        monto
      }
    }
  }
`;

const OBTENER_FACTURAS_CLIENTE = gql`
  query GetFacturasByCliente($clienteId: Int!) {
    getFacturasByClienteId(clienteId: $clienteId) {
      facturaId
      clienteId
      fechaLectura
      descripcion
      monto
      estado {
        nombre
      }
    }
  }
`;

const CREAR_PAGO = gql`
  mutation RegistrarPago($facturaId: Int!, $fechaPago: String!, $monto: Float!, $cuentaId: ID) {
    createPago(
      facturaId: $facturaId
      fechaPago: $fechaPago
      monto: $monto
      cuentaId: $cuentaId
    ) {
      pagoId
      facturaId
    }
  }
`;

const ACTUALIZAR_FACTURA_ESTADO = gql`
  mutation ActualizarFacturaEstado($facturaId: ID!, $estadoNombre: String!) {
    updateFactura(facturaId: $facturaId, estadoNombre: $estadoNombre) {
      facturaId
      estado {
        nombre
      }
    }
  }
`;

export function ClientDashboard() {
  const navigate = useNavigate();
  const session = getSession();

  useEffect(() => {
    if (!session || session.rol !== 'CLIENTE') {
      navigate('/', { replace: true });
    }
  }, [session, navigate]);

  const usuarioId = session?.id ?? '';
  const [registrandoPagoId, setRegistrandoPagoId] = useState(null);
  const [pagoFeedback, setPagoFeedback] = useState({ type: null, message: '' });

  const {
    data: usuarioData,
    loading: loadingUsuario,
    error: errorUsuario,
  } = useQuery(OBTENER_USUARIO, {
    skip: !session,
    variables: { id: usuarioId, usuarioEmail: session?.email ?? '' },
  });

  const {
    data: clienteData,
    loading: loadingCliente,
    error: errorCliente,
  } = useQuery(OBTENER_CLIENTE, {
    skip: !session,
    variables: { usuarioId },
  });

  if (!session || session.rol !== 'CLIENTE') {
    return null;
  }

  const handleLogout = () => {
    clearSession();
    navigate('/', { replace: true });
  };

  const usuario = usuarioData?.obtenerUsuarioPorId ?? null;
  const cliente = clienteData?.obtenerClientePorUsuarioId ?? null;
  const clienteIdNumber =
    cliente && !Number.isNaN(Number(cliente.id)) ? Number(cliente.id) : null;

  const codigoCliente = cliente?.codigoCliente ?? null;
  const codigoClienteNumber =
    codigoCliente && !Number.isNaN(Number(codigoCliente)) ? Number(codigoCliente) : null;
  const clienteIdParaFacturas =
    clienteIdNumber ?? codigoClienteNumber ?? session?.codigoCliente ?? null;

  const {
    data: facturasData,
    loading: loadingFacturas,
    error: errorFacturas,
    refetch: refetchFacturas,
  } = useQuery(OBTENER_FACTURAS_CLIENTE, {
    skip: clienteIdParaFacturas == null,
    variables:
      clienteIdParaFacturas == null
        ? undefined
        : { clienteId: Number(clienteIdParaFacturas) },
    context: { service: 'facturas' },
  });

  const {
    data: cuentaData,
    loading: loadingCuenta,
    error: errorCuenta,
    refetch: refetchCuenta,
  } = useQuery(OBTENER_CUENTA_CLIENTE, {
    skip: clienteIdNumber == null,
    variables:
      clienteIdNumber == null ? undefined : { clienteId: clienteIdNumber },
    context: { service: 'pagos' },
  });

  const cuenta = cuentaData?.getCuentaByClienteId ?? null;
  const pagos = cuenta?.pagos ?? [];
  const saldo = cuenta?.saldo ?? 0;
  const facturas = facturasData?.getFacturasByClienteId ?? [];
  const facturasPorEstado = {
    pendientes: [],
    pagadas: [],
    vencidas: [],
  };
  if (Array.isArray(facturas) && facturas.length > 0) {
    facturas.forEach((factura) => {
    const estadoNombre = factura?.estado?.nombre?.toLowerCase() ?? '';
    if (estadoNombre.includes('pagad')) {
      facturasPorEstado.pagadas.push(factura);
    } else if (estadoNombre.includes('vencid')) {
      facturasPorEstado.vencidas.push(factura);
      } else {
        facturasPorEstado.pendientes.push(factura);
      }
    });
  }

  const [crearPago] = useMutation(CREAR_PAGO, {
    context: { service: 'pagos' },
  });

  const [actualizarFacturaEstado] = useMutation(ACTUALIZAR_FACTURA_ESTADO, {
    context: { service: 'facturas' },
  });

  const handleRegistrarPago = async (factura) => {
    setPagoFeedback({ type: null, message: '' });
    if (!cuenta || !cuenta.cuentaId) {
      setPagoFeedback({
        type: 'error',
        message: 'No se encontró una cuenta asociada. Comunícate con soporte.',
      });
      return;
    }
    const monto = Number(factura?.monto);
    if (!Number.isFinite(monto) || monto <= 0) {
      setPagoFeedback({
        type: 'error',
        message: 'El monto de la factura no es válido para registrar el pago.',
      });
      return;
    }
    const saldoDisponible = Number(saldo);
    if (!Number.isFinite(saldoDisponible) || saldoDisponible < monto) {
      setPagoFeedback({
        type: 'error',
        message:
          'No cuentas con saldo suficiente para pagar esta factura. Realiza una recarga o verifica tus movimientos.',
      });
      return;
    }
    try {
      setRegistrandoPagoId(factura.facturaId);
      const fechaPago = new Date().toISOString().split('T')[0];
      await crearPago({
        variables: {
          facturaId: Number(factura.facturaId),
          fechaPago,
          monto,
          cuentaId: cuenta.cuentaId != null ? Number(cuenta.cuentaId) : null,
        },
      });
      await actualizarFacturaEstado({
        variables: {
          facturaId: String(factura.facturaId),
          estadoNombre: 'Pagada',
        },
      });
      await Promise.all([refetchFacturas(), refetchCuenta()]);
      setPagoFeedback({
        type: 'success',
        message: `Se registró el pago de la factura #${factura.facturaId}.`,
      });
    } catch (error) {
      setPagoFeedback({
        type: 'error',
        message:
          error?.graphQLErrors?.[0]?.message ??
          error?.message ??
          'No se pudo registrar el pago. Inténtalo nuevamente.',
      });
    } finally {
      setRegistrandoPagoId(null);
    }
  };

  return (
    <div className="dashboard">
      <header className="dashboard-header">
        <div>
          <h1>Mi cuenta</h1>
          <p>{session.email}</p>
        </div>
        <button className="logout-button" onClick={handleLogout}>
          Cerrar sesión
        </button>
      </header>

      <section className="dashboard-section">
        <h2>Datos personales</h2>
        {loadingUsuario && <div className="loading">Cargando datos…</div>}
        {errorUsuario && (
          <div className="error">Error al obtener datos: {errorUsuario.message}</div>
        )}
        {usuario ? (
          <ul className="detail-list">
            <li>
              <strong>Nombre:</strong> {usuario.nombre} {usuario.apellido}
            </li>
            <li>
              <strong>Email:</strong> {usuario.email}
            </li>
            <li>
              <strong>Estado:</strong> {usuario.activo ? 'Activo' : 'Inactivo'}
            </li>
            <li>
              <strong>Creado:</strong>{' '}
              {usuario.createdAt
                ? new Date(usuario.createdAt).toLocaleString()
                : 'Sin registro'}
            </li>
          </ul>
        ) : (
          <p className="empty-state">No se encontraron tus datos.</p>
        )}
      </section>

      <section className="dashboard-section">
        <h2>Perfil de cliente</h2>
        {loadingCliente && <div className="loading">Cargando perfil…</div>}
        {errorCliente && (
          <div className="error">Error al obtener perfil: {errorCliente.message}</div>
        )}
        {cliente ? (
          <ul className="detail-list">
            <li>
              <strong>Código cliente:</strong> {cliente.codigoCliente}
            </li>
            <li>
              <strong>Dirección:</strong> {cliente.direccion ?? '—'}
            </li>
            <li>
              <strong>Teléfono:</strong> {cliente.telefono ?? '—'}
            </li>
            <li>
              <strong>Documento:</strong> {cliente.documentoIdentidad ?? '—'}
            </li>
            <li>
              <strong>Creado:</strong>{' '}
              {cliente.createdAt
                ? new Date(cliente.createdAt).toLocaleString()
                : 'Sin registro'}
            </li>
          </ul>
        ) : (
          <p className="empty-state">
            Todavía no tienes un perfil de cliente asignado.
          </p>
        )}
      </section>

      <section className="dashboard-section">
        <h2>Mis facturas</h2>
        {clienteIdParaFacturas == null && (
          <p className="empty-state">
            No se pudo obtener un identificador de cliente válido para consultar las facturas.
          </p>
        )}
        {clienteIdParaFacturas != null && (
          <>
            {loadingFacturas && <div className="loading">Cargando facturas…</div>}
            {errorFacturas && (
              <div className="error">Error al obtener facturas: {errorFacturas.message}</div>
            )}
            {pagoFeedback.message && (
              <div className={pagoFeedback.type === 'success' ? 'success' : 'error'}>
                {pagoFeedback.message}
              </div>
            )}
            {!loadingFacturas && !errorFacturas && (
              <>
                {facturas.length > 0 ? (
                  <div className="facturas-grid">
                    {[
                      { titulo: 'Facturas pendientes', items: facturasPorEstado.pendientes },
                      { titulo: 'Facturas vencidas', items: facturasPorEstado.vencidas },
                      { titulo: 'Facturas pagadas', items: facturasPorEstado.pagadas },
                    ].map(({ titulo, items }) => (
                      <div className="factura-column" key={titulo}>
                        <h3>{titulo}</h3>
                        {items.length > 0 ? (
                          <div className="table">
                            <div className="facturas-table table">
                            <div className="table-header">
                              <span>Factura</span>
                              <span>Fecha lectura</span>
                              <span>Monto</span>
                              <span>Estado</span>
                            </div>
                            {items.map((factura) => {
                              const montoNumber = Number(factura.monto);
                              const montoDisplay = Number.isFinite(montoNumber)
                                ? `S/ ${montoNumber.toFixed(2)}`
                                : '—';
                              return (
                                <div className="table-row" key={factura.facturaId}>
                                  <span>
                                    #{factura.facturaId}
                                    <small>{factura.descripcion}</small>
                                  </span>
                                  <span>
                                    {factura.fechaLectura
                                      ? new Date(factura.fechaLectura).toLocaleDateString()
                                      : 'Sin fecha'}
                                    <small>Lectura registrada</small>
                                  </span>
                                  <span>
                                    {montoDisplay}
                                    <small>Monto facturado</small>
                                  </span>
                                  <span>
                                    {factura.estado?.nombre ?? 'Sin estado'}
                                    <small>Estado actual</small>
                                    {titulo === 'Facturas pendientes' && (
                                      <button
                                        className="pay-button"
                                        type="button"
                                        onClick={() => handleRegistrarPago(factura)}
                                        disabled={registrandoPagoId === factura.facturaId}
                                      >
                                        {registrandoPagoId === factura.facturaId
                                          ? 'Registrando…'
                                          : 'Registrar pago'}
                                      </button>
                                    )}
                                  </span>
                                </div>
                              );
                            })}
                            </div>
                          </div>
                        ) : (
                          <p className="empty-state">No hay registros en esta categoría.</p>
                        )}
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="empty-state">No se encontraron facturas registradas.</p>
                )}
              </>
            )}
          </>
        )}
      </section>

      <section className="dashboard-section">
        <h2>Historial de pagos</h2>
        {clienteIdNumber == null && (
          <p className="empty-state">
            No se pudo obtener un identificador de cliente válido para consultar
            los pagos.
          </p>
        )}
        {clienteIdNumber != null && (
          <>
            {loadingCuenta && (
              <div className="loading">Cargando información de pagos…</div>
            )}
            {errorCuenta && (
              <div className="error">
                Error al obtener pagos: {errorCuenta.message}
              </div>
            )}
            {!loadingCuenta && !errorCuenta && cuenta && (
              <>
                <ul className="detail-list">
                  <li>
                    <strong>ID de cuenta:</strong> {cuenta.cuentaId}
                  </li>
                  <li>
                    <strong>Saldo actual:</strong>{' '}
                    {Number.isFinite(Number(saldo)) ? `S/ ${Number(saldo).toFixed(2)}` : '—'}
                  </li>
                  <li>
                    <strong>Pagos registrados:</strong> {pagos.length}
                  </li>
                  <li>
                    <strong>Movimientos:</strong>{' '}
                    {cuenta.movimientos?.length ?? 0}
                  </li>
                </ul>
                {pagos.length > 0 ? (
                  <div className="table">
                    <div className="table-header">
                      <span>Factura</span>
                      <span>Fecha de pago</span>
                      <span>Monto</span>
                      <span>ID de pago</span>
                    </div>
                    {pagos.map((pago) => (
                      <div className="table-row" key={pago.pagoId}>
                        <span>
                          #{pago.facturaId}
                          <small>Factura asociada</small>
                        </span>
                        <span>
                          {pago.fechaPago
                            ? new Date(pago.fechaPago).toLocaleDateString()
                            : 'Sin fecha'}
                          <small>Fecha registrada</small>
                        </span>
                        <span>
                          S/ {pago.monto?.toFixed(2)}
                          <small>Monto abonado</small>
                        </span>
                        <span>
                          {pago.pagoId}
                          <small>Identificador</small>
                        </span>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="empty-state">
                    Aún no se registran pagos para tu cuenta.
                  </p>
                )}
              </>
            )}
            {!loadingCuenta && !errorCuenta && !cuenta && (
              <p className="empty-state">
                No se encontró una cuenta de pagos asociada a tu perfil.
              </p>
            )}
          </>
        )}
      </section>
    </div>
  );
}