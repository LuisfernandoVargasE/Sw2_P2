import { useCallback, useEffect, useMemo, useState } from 'react';
import { gql } from '@apollo/client';
import { useMutation, useQuery } from '@apollo/client/react';
import { useNavigate } from 'react-router-dom';
import { getSession, clearSession } from '../utils/session';
import jsPDF from 'jspdf';
import autoTable from 'jspdf-autotable';
import { ConsultasInteligentes } from '../components/ConsultasInteligentes';
import { DashboardGraphics } from '../components/DashboardGraphics';

import '../App.css';

const OBTENER_USUARIOS = gql`
  query ObtenerTodosLosUsuarios($usuarioEmail: String!) {
    obtenerTodosLosUsuarios(usuarioEmail: $usuarioEmail) {
      id
      nombre
      apellido
      email
      rol
      activo
    }
  }
`;

const OBTENER_CLIENTES = gql`
  query ObtenerTodosLosClientes {
    obtenerTodosLosClientes {
      id
      codigoCliente
      direccion
      telefono
      documentoIdentidad
      createdAt
      usuario {
        id
        nombre
        apellido
        email
      }
    }
  }
`;

const OBTENER_PAGOS = gql`
  query ObtenerPagos {
    getAllPagos {
      pagoId
      facturaId
      fechaPago
      monto
      cuenta {
        cuentaId
        clienteId
      }
    }
  }
`;

const OBTENER_FACTURAS = gql`
  query ObtenerFacturas {
    getAllFacturas {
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

const CREAR_FACTURA = gql`
  mutation CrearFactura(
    $clienteId: Int!
    $fechaLectura: String!
    $descripcion: String!
    $monto: Float!
    $estadoNombre: String
  ) {
    createFactura(
      clienteId: $clienteId
      fechaLectura: $fechaLectura
      descripcion: $descripcion
      monto: $monto
      estadoNombre: $estadoNombre
    ) {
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

const CREAR_MOVIMIENTO = gql`
  mutation RecargarSaldo($clienteId: Int!, $monto: Float!, $fecha: String) {
    createMovimiento(clienteId: $clienteId, monto: $monto, fecha: $fecha) {
      movimientoId
      fecha
      monto
    }
  }
`;

const GENERAR_REPORTE = gql`
  query GenerarReporte(
    $consulta: String!
    $tipoReporte: String
    $parametros: String
    $formato: String
    $usuarioEmail: String!
  ) {
    generarReporte(
      consulta: $consulta
      tipoReporte: $tipoReporte
      parametros: $parametros
      formato: $formato
      usuarioEmail: $usuarioEmail
    ) {
      consultaOriginal
      consultaInterpretada
      tipoReporte
      datos
      resumen {
        total
        totalMonto
        clientesConFacturasPendientes
        porRol
      }
      mensaje
      exito
    }
  }
`;

export function AdminDashboard() {
  const navigate = useNavigate();
  const session = getSession();
  const [activeTab, setActiveTab] = useState('usuarios');

  useEffect(() => {
    if (!session || session.rol !== 'ADMIN') {
      navigate('/', { replace: true });
    }
  }, [session, navigate]);

  const { data: usuariosData, loading: loadingUsuarios, error: errorUsuarios } =
    useQuery(OBTENER_USUARIOS, {
      skip: !session,
      variables: { usuarioEmail: session?.email ?? '' },
    });

  const { data: clientesData, loading: loadingClientes, error: errorClientes } =
    useQuery(OBTENER_CLIENTES, {
      skip: !session,
    });

  const { data: pagosData, loading: loadingPagos, error: errorPagos } = useQuery(OBTENER_PAGOS, {
    skip: !session,
    context: { service: 'pagos' },
  });

  const {
    data: facturasData,
    loading: loadingFacturas,
    error: errorFacturas,
    refetch: refetchFacturas,
  } = useQuery(OBTENER_FACTURAS, {
    skip: !session,
    context: { service: 'facturas' },
  });

  const allPagos = pagosData?.getAllPagos ?? [];
  const clientes = clientesData?.obtenerTodosLosClientes ?? [];
  const [clienteSearch, setClienteSearch] = useState('');
  const clientesFiltrados = useMemo(() => {
    if (!clienteSearch.trim()) {
      return clientes;
    }
    const termino = clienteSearch.trim().toLowerCase();
    return clientes.filter((cliente) => {
      const codigo = cliente?.codigoCliente ?? '';
      const email = cliente?.usuario?.email ?? '';
      return (
        codigo.toLowerCase().includes(termino) ||
        email.toLowerCase().includes(termino)
      );
    });
  }, [clientes, clienteSearch]);
  const facturas = facturasData?.getAllFacturas ?? [];

  const [filters, setFilters] = useState({
    clienteId: 'todos',
    startDate: '',
    endDate: '',
  });
  const [facturasFilters, setFacturasFilters] = useState({
    clienteId: 'todos',
    estado: 'todos',
    startDate: '',
    endDate: '',
  });
  const [facturaForm, setFacturaForm] = useState({
    clienteId: '',
    fechaLectura: '',
    descripcion: '',
    monto: '',
    estadoNombre: '',
  });
  const [facturaSuccess, setFacturaSuccess] = useState('');
  const [facturaError, setFacturaError] = useState('');
  const [recargaModalCliente, setRecargaModalCliente] = useState(null);
  const [recargaMonto, setRecargaMonto] = useState('');
  const [recargaFeedback, setRecargaFeedback] = useState({ type: null, message: '' });

  const [crearFactura, { loading: creandoFactura }] = useMutation(CREAR_FACTURA, {
    context: { service: 'facturas' },
  });

  const [recargarSaldo, { loading: loadingRecarga }] = useMutation(CREAR_MOVIMIENTO, {
    context: { service: 'pagos' },
  });

  const normalizarMonto = (valor) => {
    if (typeof valor === 'number' && Number.isFinite(valor)) {
      return valor;
    }
    const convertido = Number(valor);
    return Number.isFinite(convertido) ? convertido : 0;
  };

  const getDateInfo = (fechaStr) => {
    if (!fechaStr) {
      return {
        key: 'sin-fecha',
        label: 'Sin fecha',
        timestamp: Number.NEGATIVE_INFINITY,
      };
    }
    const fecha = new Date(fechaStr);
    if (Number.isNaN(fecha.getTime())) {
      return {
        key: fechaStr,
        label: fechaStr,
        timestamp: Number.NEGATIVE_INFINITY,
      };
    }
    return {
      key: fecha.toISOString().slice(0, 10),
      label: fecha.toLocaleDateString('es-ES'),
      timestamp: fecha.getTime(),
    };
  };

  const getMonthInfo = (fechaStr) => {
    if (!fechaStr) {
      return {
        key: 'sin-mes',
        label: 'Sin fecha',
        timestamp: Number.NEGATIVE_INFINITY,
      };
    }
    const fecha = new Date(fechaStr);
    if (Number.isNaN(fecha.getTime())) {
      return {
        key: fechaStr,
        label: fechaStr,
        timestamp: Number.NEGATIVE_INFINITY,
      };
    }
    const year = fecha.getFullYear();
    const monthIndex = fecha.getMonth();
    return {
      key: `${year}-${String(monthIndex + 1).padStart(2, '0')}`,
      label: fecha.toLocaleDateString('es-ES', { month: 'long', year: 'numeric' }),
      timestamp: new Date(year, monthIndex, 1).getTime(),
    };
  };

  const clientesPorId = useMemo(() => {
    const map = new Map();
    clientes.forEach((cliente) => {
      if (!cliente) return;
      const claves = new Set();
      if (cliente.id !== undefined && cliente.id !== null) {
        claves.add(cliente.id);
        claves.add(String(cliente.id));
      }
      const numericId = Number(cliente.id);
      if (!Number.isNaN(numericId)) {
        claves.add(numericId);
        claves.add(String(numericId));
      }
      claves.forEach((clave) => map.set(clave, cliente));
    });
    return map;
  }, [clientes]);

  const getClienteDetails = useCallback(
    (clienteId) => {
      if (clienteId === undefined || clienteId === null) {
        return {
          displayName: '—',
          codigoCliente: null,
          email: null,
        };
      }
      const key = String(clienteId);
      const cliente =
        clientesPorId.get(key) ??
        clientesPorId.get(Number(clienteId)) ??
        clientesPorId.get(clienteId);
      if (!cliente) {
        return {
          displayName: `Cliente #${key}`,
          codigoCliente: null,
          email: null,
        };
      }
      const nombre = `${cliente.usuario?.nombre ?? ''} ${cliente.usuario?.apellido ?? ''}`.trim();
      return {
        displayName: nombre || cliente.usuario?.email || `Cliente #${key}`,
        codigoCliente: cliente.codigoCliente ?? null,
        email: cliente.usuario?.email ?? null,
      };
    },
    [clientesPorId],
  );

  const filteredPagos = useMemo(() => {
    if (!allPagos.length) return [];
    const startDate = filters.startDate ? new Date(filters.startDate) : null;
    const endDate = filters.endDate ? new Date(filters.endDate) : null;
    const startTimestamp =
      startDate && !Number.isNaN(startDate.getTime())
        ? new Date(startDate.setHours(0, 0, 0, 0)).getTime()
        : null;
    const endTimestamp =
      endDate && !Number.isNaN(endDate.getTime())
        ? new Date(endDate.setHours(23, 59, 59, 999)).getTime()
        : null;
    return allPagos.filter((pago) => {
      const clienteId = pago.cuenta?.clienteId;
      if (filters.clienteId !== 'todos') {
        if (clienteId === undefined || clienteId === null) {
          return false;
        }
        if (String(clienteId) !== filters.clienteId) {
          return false;
        }
      }
      if (!filters.startDate && !filters.endDate) {
        return true;
      }
      const fecha = pago.fechaPago ? new Date(pago.fechaPago) : null;
      const timestamp = fecha && !Number.isNaN(fecha.getTime()) ? fecha.getTime() : null;
      if (startTimestamp !== null && timestamp !== null && timestamp < startTimestamp) {
        return false;
      }
      if (endTimestamp !== null && timestamp !== null && timestamp > endTimestamp) {
        return false;
      }
      return true;
    });
  }, [allPagos, filters]);

  const hasActiveFilters =
    filters.clienteId !== 'todos' || Boolean(filters.startDate) || Boolean(filters.endDate);

  const clienteOptions = useMemo(() => {
    return clientes
      .map((cliente) => {
        if (!cliente) return null;
        const detalles = getClienteDetails(cliente.id);
        return {
          value: String(cliente.id),
          label: detalles.displayName || `Cliente #${cliente.id}`,
        };
      })
      .filter(Boolean)
      .sort((a, b) => a.label.localeCompare(b.label, 'es', { sensitivity: 'base' }));
  }, [clientes, getClienteDetails]);

  const filteredFacturas = useMemo(() => {
    if (!facturas.length) return [];
    const startDate = facturasFilters.startDate ? new Date(facturasFilters.startDate) : null;
    const endDate = facturasFilters.endDate ? new Date(facturasFilters.endDate) : null;
    const startTimestamp =
      startDate && !Number.isNaN(startDate.getTime())
        ? new Date(startDate.setHours(0, 0, 0, 0)).getTime()
        : null;
    const endTimestamp =
      endDate && !Number.isNaN(endDate.getTime())
        ? new Date(endDate.setHours(23, 59, 59, 999)).getTime()
        : null;
    return facturas.filter((factura) => {
      const clienteId = factura.clienteId;
      if (facturasFilters.clienteId !== 'todos') {
        if (clienteId === undefined || clienteId === null) {
          return false;
        }
        if (String(clienteId) !== facturasFilters.clienteId) {
          return false;
        }
      }
      if (facturasFilters.estado !== 'todos') {
        const estadoNombre = factura.estado?.nombre?.trim().toLowerCase() ?? 'sin estado';
        if (estadoNombre !== facturasFilters.estado.toLowerCase()) {
          return false;
        }
      }
      if (!facturasFilters.startDate && !facturasFilters.endDate) {
        return true;
      }
      const fecha = factura.fechaLectura ? new Date(factura.fechaLectura) : null;
      const timestamp = fecha && !Number.isNaN(fecha.getTime()) ? fecha.getTime() : null;
      if (startTimestamp !== null && timestamp !== null && timestamp < startTimestamp) {
        return false;
      }
      if (endTimestamp !== null && timestamp !== null && timestamp > endTimestamp) {
        return false;
      }
      return true;
    });
  }, [facturas, facturasFilters]);

  const hasActiveFacturasFilters =
    facturasFilters.clienteId !== 'todos' ||
    facturasFilters.estado !== 'todos' ||
    Boolean(facturasFilters.startDate) ||
    Boolean(facturasFilters.endDate);

  const estadoOptions = useMemo(() => {
    const estadosSet = new Set();
    facturas.forEach((factura) => {
      const estadoNombre = factura.estado?.nombre?.trim();
      if (estadoNombre && estadoNombre.length > 0) {
        estadosSet.add(estadoNombre);
      } else {
        estadosSet.add('Sin estado');
      }
    });
    return Array.from(estadosSet).sort((a, b) => a.localeCompare(b, 'es', { sensitivity: 'base' }));
  }, [facturas]);

  const resumenGeneral = useMemo(() => {
    if (!filteredPagos.length) {
      return {
        totalPagos: 0,
        totalMonto: 0,
        clientesUnicos: 0,
        montoPromedio: 0,
        ultimoPagoLabel: '—',
      };
    }
    let totalMonto = 0;
    let maxTimestamp = Number.NEGATIVE_INFINITY;
    const clientesSet = new Set();
    filteredPagos.forEach((pago) => {
      totalMonto += normalizarMonto(pago.monto);
      const info = getDateInfo(pago.fechaPago);
      if (info.timestamp > maxTimestamp) {
        maxTimestamp = info.timestamp;
      }
      const clienteId = pago.cuenta?.clienteId;
      if (clienteId !== undefined && clienteId !== null) {
        clientesSet.add(String(clienteId));
      }
    });
    return {
      totalPagos: filteredPagos.length,
      totalMonto,
      clientesUnicos: clientesSet.size,
      montoPromedio: filteredPagos.length > 0 ? totalMonto / filteredPagos.length : 0,
      ultimoPagoLabel:
        maxTimestamp > Number.NEGATIVE_INFINITY
          ? new Date(maxTimestamp).toLocaleString('es-ES')
          : '—',
    };
  }, [filteredPagos]);

  const pagosPorFecha = useMemo(() => {
    if (!filteredPagos.length) return [];
    const mapa = new Map();
    filteredPagos.forEach((pago) => {
      const info = getDateInfo(pago.fechaPago);
      const entry =
        mapa.get(info.key) ??
        {
          fecha: info.label,
          timestamp: info.timestamp,
          totalMonto: 0,
          totalPagos: 0,
        };
      entry.totalMonto += normalizarMonto(pago.monto);
      entry.totalPagos += 1;
      mapa.set(info.key, entry);
    });
    return Array.from(mapa.values())
      .map((entry) => ({
        ...entry,
        montoPromedio: entry.totalPagos > 0 ? entry.totalMonto / entry.totalPagos : 0,
      }))
      .sort((a, b) => b.timestamp - a.timestamp);
  }, [filteredPagos]);

  const pagosPorCliente = useMemo(() => {
    if (!filteredPagos.length) return [];
    const mapa = new Map();
    filteredPagos.forEach((pago) => {
      const clienteId = pago.cuenta?.clienteId;
      if (clienteId === undefined || clienteId === null) return;
      const key = String(clienteId);
      const info = getDateInfo(pago.fechaPago);
      const entry =
        mapa.get(key) ??
        {
          clienteId: key,
          totalMonto: 0,
          totalPagos: 0,
          ultimoPagoTimestamp: Number.NEGATIVE_INFINITY,
          ultimoPagoLabel: '—',
        };
      entry.totalMonto += normalizarMonto(pago.monto);
      entry.totalPagos += 1;
      if (info.timestamp > entry.ultimoPagoTimestamp) {
        entry.ultimoPagoTimestamp = info.timestamp;
        entry.ultimoPagoLabel = info.timestamp > Number.NEGATIVE_INFINITY ? info.label : '—';
      }
      mapa.set(key, entry);
    });
    return Array.from(mapa.values())
      .map((entry) => {
        const detalles = getClienteDetails(entry.clienteId);
        return {
          ...entry,
          displayName: detalles.displayName,
          email: detalles.email,
          codigoCliente: detalles.codigoCliente,
        };
      })
      .sort((a, b) => b.totalMonto - a.totalMonto);
  }, [filteredPagos, getClienteDetails]);

  const pagosPorMes = useMemo(() => {
    if (!filteredPagos.length) return [];
    const mapa = new Map();
    filteredPagos.forEach((pago) => {
      const info = getMonthInfo(pago.fechaPago);
      const entry =
        mapa.get(info.key) ??
        {
          mes: info.label,
          timestamp: info.timestamp,
          totalMonto: 0,
          totalPagos: 0,
          clientesSet: new Set(),
        };
      entry.totalMonto += normalizarMonto(pago.monto);
      entry.totalPagos += 1;
      const clienteId = pago.cuenta?.clienteId;
      if (clienteId !== undefined && clienteId !== null) {
        entry.clientesSet.add(String(clienteId));
      }
      mapa.set(info.key, entry);
    });
    return Array.from(mapa.values())
      .map((entry) => ({
        mes: entry.mes,
        timestamp: entry.timestamp,
        totalMonto: entry.totalMonto,
        totalPagos: entry.totalPagos,
        clientesUnicos: entry.clientesSet.size,
      }))
      .sort((a, b) => b.timestamp - a.timestamp);
  }, [filteredPagos]);

  const totalPagos = allPagos.length;
  const filteredPagosCount = filteredPagos.length;
  const totalFacturas = facturas.length;
  const filteredFacturasCount = filteredFacturas.length;

  const facturasResumen = useMemo(() => {
    if (!filteredFacturas.length) {
      return {
        totalFacturas: 0,
        totalMonto: 0,
        clientesUnicos: 0,
        montoPromedio: 0,
        ultimaFacturaLabel: '—',
      };
    }
    let totalMonto = 0;
    let maxTimestamp = Number.NEGATIVE_INFINITY;
    const clientesSet = new Set();
    filteredFacturas.forEach((factura) => {
      totalMonto += normalizarMonto(factura.monto);
      const info = getDateInfo(factura.fechaLectura);
      if (info.timestamp > maxTimestamp) {
        maxTimestamp = info.timestamp;
      }
      const clienteId = factura.clienteId;
      if (clienteId !== undefined && clienteId !== null) {
        clientesSet.add(String(clienteId));
      }
    });
    return {
      totalFacturas: filteredFacturas.length,
      totalMonto,
      clientesUnicos: clientesSet.size,
      montoPromedio: filteredFacturas.length > 0 ? totalMonto / filteredFacturas.length : 0,
      ultimaFacturaLabel:
        maxTimestamp > Number.NEGATIVE_INFINITY
          ? new Date(maxTimestamp).toLocaleString('es-ES')
          : '—',
    };
  }, [filteredFacturas]);

  const facturasPorFecha = useMemo(() => {
    if (!filteredFacturas.length) return [];
    const mapa = new Map();
    filteredFacturas.forEach((factura) => {
      const info = getDateInfo(factura.fechaLectura);
      const entry =
        mapa.get(info.key) ??
        {
          fecha: info.label,
          timestamp: info.timestamp,
          totalMonto: 0,
          totalFacturas: 0,
        };
      entry.totalMonto += normalizarMonto(factura.monto);
      entry.totalFacturas += 1;
      mapa.set(info.key, entry);
    });
    return Array.from(mapa.values())
      .map((entry) => ({
        ...entry,
        montoPromedio: entry.totalFacturas > 0 ? entry.totalMonto / entry.totalFacturas : 0,
      }))
      .sort((a, b) => b.timestamp - a.timestamp);
  }, [filteredFacturas]);

  const facturasPorCliente = useMemo(() => {
    if (!filteredFacturas.length) return [];
    const mapa = new Map();
    filteredFacturas.forEach((factura) => {
      const clienteId = factura.clienteId;
      if (clienteId === undefined || clienteId === null) return;
      const key = String(clienteId);
      const info = getDateInfo(factura.fechaLectura);
      const entry =
        mapa.get(key) ??
        {
          clienteId: key,
          totalMonto: 0,
          totalFacturas: 0,
          ultimaFacturaTimestamp: Number.NEGATIVE_INFINITY,
          ultimaFacturaLabel: '—',
        };
      entry.totalMonto += normalizarMonto(factura.monto);
      entry.totalFacturas += 1;
      if (info.timestamp > entry.ultimaFacturaTimestamp) {
        entry.ultimaFacturaTimestamp = info.timestamp;
        entry.ultimaFacturaLabel = info.timestamp > Number.NEGATIVE_INFINITY ? info.label : '—';
      }
      mapa.set(key, entry);
    });
    return Array.from(mapa.values())
      .map((entry) => {
        const detalles = getClienteDetails(entry.clienteId);
        return {
          ...entry,
          displayName: detalles.displayName,
          email: detalles.email,
          codigoCliente: detalles.codigoCliente,
        };
      })
      .sort((a, b) => b.totalMonto - a.totalMonto);
  }, [filteredFacturas, getClienteDetails]);

  const facturasPorEstado = useMemo(() => {
    if (!filteredFacturas.length) return [];
    const mapa = new Map();
    filteredFacturas.forEach((factura) => {
      const estadoNombre = factura.estado?.nombre?.trim() || 'Sin estado';
      const entry =
        mapa.get(estadoNombre) ??
        {
          estado: estadoNombre,
          totalFacturas: 0,
          totalMonto: 0,
        };
      entry.totalFacturas += 1;
      entry.totalMonto += normalizarMonto(factura.monto);
      mapa.set(estadoNombre, entry);
    });
    return Array.from(mapa.values()).sort((a, b) => b.totalFacturas - a.totalFacturas);
  }, [filteredFacturas]);

  const formatMonto = (monto) =>
    typeof monto === 'number' && Number.isFinite(monto) ? `$${monto.toFixed(2)}` : '—';

  const formatFechaPago = (fechaPago) => {
    if (!fechaPago) return '—';
    const fecha = new Date(fechaPago);
    return Number.isNaN(fecha.getTime()) ? fechaPago : fecha.toLocaleString();
  };

  const handleClienteFilterChange = (event) => {
    setFilters((current) => ({
      ...current,
      clienteId: event.target.value,
    }));
  };

  const handleDateFilterChange = (key) => (event) => {
    setFilters((current) => ({
      ...current,
      [key]: event.target.value,
    }));
  };

  const handleResetFilters = () => {
    setFilters({
      clienteId: 'todos',
      startDate: '',
      endDate: '',
    });
  };

  const handleFacturaInputChange = (event) => {
    const { name, value } = event.target;
    setFacturaForm((current) => ({
      ...current,
      [name]: value,
    }));
  };

  const handleFacturaSubmit = async (event) => {
    event.preventDefault();
    setFacturaSuccess('');
    setFacturaError('');
    const clienteIdNumber = Number(facturaForm.clienteId);
    if (!Number.isInteger(clienteIdNumber) || clienteIdNumber <= 0) {
      setFacturaError('Selecciona un cliente válido.');
      return;
    }
    if (!facturaForm.fechaLectura) {
      setFacturaError('Selecciona la fecha de lectura de la factura.');
      return;
    }
    const descripcion = facturaForm.descripcion.trim();
    if (!descripcion) {
      setFacturaError('Ingresa una descripción para la factura.');
      return;
    }
    const montoNumber = Number(facturaForm.monto);
    if (!Number.isFinite(montoNumber) || montoNumber <= 0) {
      setFacturaError('Ingresa un monto válido mayor que cero.');
      return;
    }
    const estadoNombre = facturaForm.estadoNombre.trim();
    const variables = {
      clienteId: clienteIdNumber,
      fechaLectura: facturaForm.fechaLectura,
      descripcion,
      monto: montoNumber,
      ...(estadoNombre ? { estadoNombre } : {}),
    };

    try {
      await crearFactura({ variables });
      setFacturaSuccess('Factura registrada correctamente.');
      setFacturaForm({
        clienteId: '',
        fechaLectura: '',
        descripcion: '',
        monto: '',
        estadoNombre: '',
      });
      await refetchFacturas();
    } catch (error) {
      const message =
        error?.graphQLErrors?.[0]?.message ??
        error?.message ??
        'Ocurrió un error al registrar la factura.';
      setFacturaError(message);
    }
  };

  const abrirRecargaModal = (cliente) => {
    setRecargaModalCliente(cliente);
    setRecargaMonto('');
    setRecargaFeedback({ type: null, message: '' });
  };

  const cerrarRecargaModal = () => {
    setRecargaModalCliente(null);
    setRecargaFeedback({ type: null, message: '' });
    setRecargaMonto('');
  };

  const handleRecargaSubmit = async (event) => {
    event.preventDefault();
    if (!recargaModalCliente) return;
    setRecargaFeedback({ type: null, message: '' });
    const montoNumber = Number(recargaMonto);
    if (!Number.isFinite(montoNumber) || montoNumber <= 0) {
      setRecargaFeedback({
        type: 'error',
        message: 'Ingresa un monto válido mayor a cero.',
      });
      return;
    }
    try {
      await recargarSaldo({
        variables: {
          clienteId: Number(recargaModalCliente.id),
          monto: montoNumber,
          fecha: new Date().toISOString().split('T')[0],
        },
      });
      setRecargaFeedback({
        type: 'success',
        message: `Se recargó S/ ${montoNumber.toFixed(2)} al cliente ${recargaModalCliente.codigoCliente}.`,
      });
      setRecargaMonto('');
      setTimeout(() => {
        cerrarRecargaModal();
      }, 1500);
    } catch (error) {
      setRecargaFeedback({
        type: 'error',
        message:
          error?.graphQLErrors?.[0]?.message ??
          error?.message ??
          'No se pudo completar la recarga. Inténtalo nuevamente.',
      });
    }
  };

  const exportPagosToCSV = () => {
    if (!filteredPagosCount) {
      return;
    }
    const headers = [
      'ID pago',
      'Factura',
      'Fecha',
      'Monto',
      'Cliente',
      'Código cliente',
      'Email cliente',
      'Cuenta',
    ];
    const rows = filteredPagos.map((pago) => {
      const clienteId = pago.cuenta?.clienteId;
      const detalles = getClienteDetails(clienteId);
      return [
        pago.pagoId ?? '',
        pago.facturaId ?? '',
        formatFechaPago(pago.fechaPago),
        normalizarMonto(pago.monto),
        detalles.displayName ?? '',
        detalles.codigoCliente ?? '',
        detalles.email ?? '',
        pago.cuenta?.cuentaId ?? '',
      ];
    });
    const csvContent = [headers, ...rows]
      .map((row) =>
        row
          .map((value) => {
            const stringValue = String(value ?? '').replace(/"/g, '""');
            return `"${stringValue}"`;
          })
          .join(';'),
      )
      .join('\n');
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    const fecha = new Date().toISOString().split('T')[0];
    link.setAttribute('download', `reporte-pagos-${fecha}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  };

  const exportPagosToPDF = () => {
    if (!filteredPagosCount) {
      return;
    }
    const fecha = new Date().toISOString().split('T')[0];
    const doc = new jsPDF({ orientation: 'landscape' });
    doc.setFontSize(16);
    doc.text('Reporte de pagos', 14, 20);
    doc.setFontSize(11);
    doc.text(`Generado: ${new Date().toLocaleString('es-ES')}`, 14, 30);
    doc.text(
      `Total recaudado: ${formatMonto(resumenGeneral.totalMonto)} | Pagos: ${
        resumenGeneral.totalPagos
      } | Clientes: ${resumenGeneral.clientesUnicos}`,
      14,
      38,
    );

    autoTable(doc, {
      startY: 48,
      head: [['ID pago', 'Factura', 'Fecha', 'Monto', 'Cliente', 'Código', 'Email', 'Cuenta']],
      body: filteredPagos.map((pago) => {
        const clienteId = pago.cuenta?.clienteId;
        const detalles = getClienteDetails(clienteId);
        return [
          pago.pagoId ?? '',
          pago.facturaId ?? '',
          formatFechaPago(pago.fechaPago),
          formatMonto(normalizarMonto(pago.monto)),
          detalles.displayName ?? '',
          detalles.codigoCliente ?? '',
          detalles.email ?? '',
          pago.cuenta?.cuentaId ?? '',
        ];
      }),
      styles: {
        fontSize: 9,
        cellPadding: 3,
      },
      headStyles: {
        fillColor: [37, 99, 235],
        textColor: 255,
      },
      alternateRowStyles: {
        fillColor: [240, 246, 255],
      },
    });

    doc.save(`reporte-pagos-${fecha}.pdf`);
  };

  const handleFacturaClienteFilterChange = (event) => {
    setFacturasFilters((current) => ({
      ...current,
      clienteId: event.target.value,
    }));
  };

  const handleFacturaEstadoFilterChange = (event) => {
    setFacturasFilters((current) => ({
      ...current,
      estado: event.target.value,
    }));
  };

  const handleFacturaDateFilterChange = (key) => (event) => {
    setFacturasFilters((current) => ({
      ...current,
      [key]: event.target.value,
    }));
  };

  const handleResetFacturasFilters = () => {
    setFacturasFilters({
      clienteId: 'todos',
      estado: 'todos',
      startDate: '',
      endDate: '',
    });
  };

  const exportFacturasToCSV = () => {
    if (!filteredFacturasCount) {
      return;
    }
    const headers = [
      'ID factura',
      'Cliente',
      'Estado',
      'Fecha',
      'Monto',
      'Descripción',
      'Código cliente',
      'Email cliente',
    ];
    const rows = filteredFacturas.map((factura) => {
      const detalles = getClienteDetails(factura.clienteId);
      return [
        factura.facturaId ?? '',
        detalles.displayName ?? '',
        factura.estado?.nombre ?? 'Sin estado',
        formatFechaPago(factura.fechaLectura),
        normalizarMonto(factura.monto),
        factura.descripcion ?? '',
        detalles.codigoCliente ?? '',
        detalles.email ?? '',
      ];
    });
    const csvContent = [headers, ...rows]
      .map((row) =>
        row
          .map((value) => {
            const stringValue = String(value ?? '').replace(/"/g, '""');
            return `"${stringValue}"`;
          })
          .join(';'),
      )
      .join('\n');
    const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
    const url = URL.createObjectURL(blob);
    const fecha = new Date().toISOString().split('T')[0];
    const link = document.createElement('a');
    link.href = url;
    link.setAttribute('download', `reporte-facturas-${fecha}.csv`);
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  };

  const exportFacturasToPDF = () => {
    if (!filteredFacturasCount) {
      return;
    }
    const fecha = new Date().toISOString().split('T')[0];
    const doc = new jsPDF({ orientation: 'landscape' });
    doc.setFontSize(16);
    doc.text('Reporte de facturas', 14, 20);
    doc.setFontSize(11);
    doc.text(`Generado: ${new Date().toLocaleString('es-ES')}`, 14, 30);
    doc.text(
      `Total facturado: ${formatMonto(facturasResumen.totalMonto)} | Facturas: ${
        facturasResumen.totalFacturas
      } | Clientes: ${facturasResumen.clientesUnicos}`,
      14,
      38,
    );

    autoTable(doc, {
      startY: 48,
      head: [['ID factura', 'Cliente', 'Estado', 'Fecha', 'Monto', 'Descripción', 'Código', 'Email']],
      body: filteredFacturas.map((factura) => {
        const detalles = getClienteDetails(factura.clienteId);
        return [
          factura.facturaId ?? '',
          detalles.displayName ?? '',
          factura.estado?.nombre ?? 'Sin estado',
          formatFechaPago(factura.fechaLectura),
          formatMonto(normalizarMonto(factura.monto)),
          factura.descripcion ?? '',
          detalles.codigoCliente ?? '',
          detalles.email ?? '',
        ];
      }),
      styles: {
        fontSize: 9,
        cellPadding: 3,
      },
      headStyles: {
        fillColor: [14, 116, 144],
        textColor: 255,
      },
      alternateRowStyles: {
        fillColor: [235, 248, 255],
      },
    });

    doc.save(`reporte-facturas-${fecha}.pdf`);
  };

  if (!session || session.rol !== 'ADMIN') {
    return null;
  }

  const handleLogout = () => {
    clearSession();
    navigate('/', { replace: true });
  };

  return (
    <div className="dashboard">
      <header className="dashboard-header">
        <div>
          <h1>Panel de administración</h1>
          <p>
            Sesión: {session.nombre ?? 'Administrador'} — {session.email}
          </p>
        </div>
        <button className="logout-button" onClick={handleLogout}>
          Cerrar sesión
        </button>
      </header>
      <div className="dashboard-tabs">
        <button
          className={activeTab === 'usuarios' ? 'tab-button active' : 'tab-button'}
          onClick={() => setActiveTab('usuarios')}
        >
          Usuarios
        </button>
        <button
          className={activeTab === 'clientes' ? 'tab-button active' : 'tab-button'}
          onClick={() => setActiveTab('clientes')}
        >
          Clientes
        </button>
        <button
          className={activeTab === 'pagos' ? 'tab-button active' : 'tab-button'}
          onClick={() => setActiveTab('pagos')}
        >
          Pagos
        </button>
        <button
          className={activeTab === 'facturas' ? 'tab-button active' : 'tab-button'}
          onClick={() => setActiveTab('facturas')}
        >
          Facturas
        </button>
        <button
          className={activeTab === 'reportesPagos' ? 'tab-button active' : 'tab-button'}
          onClick={() => setActiveTab('reportesPagos')}
        >
          Reportes de Pagos
        </button>
      <button
        className={activeTab === 'reportesFacturas' ? 'tab-button active' : 'tab-button'}
        onClick={() => setActiveTab('reportesFacturas')}
      >
        Reportes de Facturas
      </button>
      <button
        className={activeTab === 'consultasInteligentes' ? 'tab-button active' : 'tab-button'}
        onClick={() => setActiveTab('consultasInteligentes')}
      >
        🔍 Reportes Dinamicos
      </button>
      <button
        className={activeTab === 'dashboardVisual' ? 'tab-button active' : 'tab-button'}
        onClick={() => setActiveTab('dashboardVisual')}
      >
        📊 Dashboard Visual
      </button>
    </div>

      {activeTab === 'usuarios' && (
      <section className="dashboard-section">
        <h2>Usuarios registrados</h2>
        {loadingUsuarios && <div className="loading">Cargando usuarios…</div>}
        {errorUsuarios && (
          <div className="error">Error al obtener usuarios: {errorUsuarios.message}</div>
        )}
        {usuariosData && usuariosData.obtenerTodosLosUsuarios.length > 0 ? (
          <div className="table">
            <div className="table-header">
              <span>Nombre</span>
              <span>Email</span>
              <span>Rol</span>
              <span>Estado</span>
            </div>
            {usuariosData.obtenerTodosLosUsuarios.map((usuario) => (
              <div className="table-row" key={usuario.id}>
                <span>
                  {usuario.nombre} {usuario.apellido}
                </span>
                <span>{usuario.email}</span>
                <span>{usuario.rol}</span>
                <span>{usuario.activo ? 'Activo' : 'Inactivo'}</span>
              </div>
            ))}
          </div>
        ) : (
          <p className="empty-state">No hay usuarios registrados.</p>
        )}
      </section>
    )}
      {activeTab === 'clientes' && (
        <section className="dashboard-section">
          <h2>Clientes</h2>
          <div className="report-controls">
            <div className="report-filters">
              <label className="filter-control">
                <span>Buscar cliente</span>
                <input
                  type="text"
                  value={clienteSearch}
                  onChange={(event) => setClienteSearch(event.target.value)}
                  placeholder="Código o correo"
                />
              </label>
            </div>
          </div>
          {loadingClientes && <div className="loading">Cargando clientes…</div>}
          {errorClientes && (
            <div className="error">Error al obtener clientes: {errorClientes.message}</div>
          )}
          {clientesFiltrados.length > 0 ? (
            <div className="table table-clientes">
              <div className="table-header">
                <span>Cliente</span>
                <span>Código</span>
                <span>Teléfono</span>
                <span>Dirección</span>
                <span>Acciones</span>
              </div>
              {clientesFiltrados.map((cliente) => (
                <div className="table-row" key={cliente.id}>
                  <span>
                    {cliente.usuario.nombre} {cliente.usuario.apellido}
                    <br />
                    <small>{cliente.usuario.email}</small>
                  </span>
                  <span>{cliente.codigoCliente}</span>
                  <span>{cliente.telefono ?? '—'}</span>
                  <span>{cliente.direccion ?? '—'}</span>
                  <span>
                    <button
                      type="button"
                      className="action-button"
                      onClick={() => abrirRecargaModal(cliente)}
                    >
                      Recargar saldo
                    </button>
                  </span>
                </div>
              ))}
            </div>
          ) : clienteSearch.trim() ? (
            <p className="empty-state">
              No se encontraron clientes que coincidan con “{clienteSearch.trim()}”.
            </p>
          ) : (
            <p className="empty-state">No hay clientes registrados.</p>
          )}
        </section>
      )}
      {activeTab === 'pagos' && (
        <section className="dashboard-section">
          <h2>Pagos registrados</h2>
          {loadingPagos && <div className="loading">Cargando pagos…</div>}
          {errorPagos && <div className="error">Error al obtener pagos: {errorPagos.message}</div>}
          {pagosData?.getAllPagos?.length > 0 ? (
            <div className="table">
              <div className="table-header">
                <span>ID pago</span>
                <span>Factura</span>
                <span>Monto</span>
                <span>Fecha</span>
                <span>Cuenta</span>
              </div>
              {pagosData?.getAllPagos?.map((pago) => (
                <div className="table-row" key={pago.pagoId}>
                  <span>{pago.pagoId}</span>
                  <span>{pago.facturaId}</span>
                  <span>{formatMonto(pago.monto)}</span>
                  <span>{formatFechaPago(pago.fechaPago)}</span>
                  <span>
                    Cuenta {pago.cuenta?.cuentaId ?? '—'}
                    <br />
                    <small>Cliente #{pago.cuenta?.clienteId ?? '—'}</small>
                  </span>
                </div>
              ))}
            </div>
          ) : (
            <p className="empty-state">No hay pagos registrados.</p>
          )}
        </section>
      )}
      {activeTab === 'facturas' && (
        <section className="dashboard-section">
          <h2>Facturas registradas</h2>
          <div className="factura-form">
            <h3>Registrar nueva factura</h3>
            <p className="report-description">
              Completa los datos para generar una nueva factura y notificar al cliente.
            </p>
            <form className="form-grid factura-form-grid" onSubmit={handleFacturaSubmit}>
              <label>
                <span>Cliente *</span>
                <select
                  name="clienteId"
                  value={facturaForm.clienteId}
                  onChange={handleFacturaInputChange}
                  required
                >
                  <option value="">Selecciona un cliente</option>
                  {clienteOptions.map((option) => (
                    <option key={option.value} value={option.value}>
                      {option.label}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                <span>Fecha de lectura *</span>
                <input
                  type="date"
                  name="fechaLectura"
                  value={facturaForm.fechaLectura}
                  onChange={handleFacturaInputChange}
                  required
                />
              </label>
              <label className="factura-span-2">
                <span>Descripción *</span>
                <input
                  type="text"
                  name="descripcion"
                  placeholder="Ej. Consumo de agua potable mes de marzo"
                  value={facturaForm.descripcion}
                  onChange={handleFacturaInputChange}
                  required
                />
              </label>
              <label>
                <span>Monto *</span>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  name="monto"
                  placeholder="0.00"
                  value={facturaForm.monto}
                  onChange={handleFacturaInputChange}
                  required
                />
              </label>
              <label>
                <span>Estado</span>
                <input
                  type="text"
                  name="estadoNombre"
                  list="estadoOptionsList"
                  placeholder="Pendiente, Pagada, etc."
                  value={facturaForm.estadoNombre}
                  onChange={handleFacturaInputChange}
                />
                <datalist id="estadoOptionsList">
                  {estadoOptions.map((estado) => (
                    <option key={estado} value={estado} />
                  ))}
                </datalist>
              </label>
              <div className="form-actions factura-span-2">
                <button type="submit" disabled={creandoFactura}>
                  {creandoFactura ? 'Registrando…' : 'Registrar factura'}
                </button>
              </div>
            </form>
            {facturaSuccess && <div className="success">{facturaSuccess}</div>}
            {facturaError && <div className="error">{facturaError}</div>}
          </div>
          {loadingFacturas && <div className="loading">Cargando facturas…</div>}
          {errorFacturas && (
            <div className="error">Error al obtener facturas: {errorFacturas.message}</div>
          )}
          {facturas.length > 0 ? (
            <div className="table">
              <div className="table-header">
                <span>Factura</span>
                <span>Cliente</span>
                <span>Fecha</span>
                <span>Monto</span>
              </div>
              {facturas.map((factura) => {
                const montoNumber = Number(factura.monto);
                const montoTexto =
                  Number.isFinite(montoNumber) && factura.monto != null
                    ? formatMonto(montoNumber)
                    : formatMonto(NaN);
                const clienteDetalles = getClienteDetails(factura.clienteId);
                return (
                  <div className="table-row" key={factura.facturaId}>
                    <span>
                      #{factura.facturaId}
                      <small>{factura.descripcion}</small>
                    </span>
                    <span>
                      {clienteDetalles.displayName}
                      {clienteDetalles.codigoCliente && (
                        <small>Código: {clienteDetalles.codigoCliente}</small>
                      )}
                    </span>
                    <span>{formatFechaPago(factura.fechaLectura)}</span>
                    <span>{montoTexto}</span>
                  </div>
                );
              })}
            </div>
          ) : (
            <p className="empty-state">No hay facturas registradas.</p>
          )}
        </section>
      )}
      {activeTab === 'reportesPagos' && (
        <section className="dashboard-section">
          <h2>Reportes de pagos</h2>
          {loadingPagos ? (
            <div className="loading">Generando reportes…</div>
          ) : errorPagos ? (
            <div className="error">Error al obtener pagos: {errorPagos.message}</div>
          ) : filteredPagosCount === 0 ? (
            <p className="empty-state">No hay pagos registrados para generar reportes.</p>
          ) : (
            <>
              <div className="report-controls">
                <div className="report-filters">
                  <label className="filter-control">
                    <span>Cliente</span>
                    <select value={filters.clienteId} onChange={handleClienteFilterChange}>
                      <option value="todos">Todos</option>
                      {clienteOptions.map((option) => (
                        <option key={option.value} value={option.value}>
                          {option.label}
                        </option>
                      ))}
                    </select>
                  </label>
                  <label className="filter-control">
                    <span>Desde</span>
                    <input
                      type="date"
                      value={filters.startDate}
                      onChange={handleDateFilterChange('startDate')}
                      max={filters.endDate || undefined}
                    />
                  </label>
                  <label className="filter-control">
                    <span>Hasta</span>
                    <input
                      type="date"
                      value={filters.endDate}
                      onChange={handleDateFilterChange('endDate')}
                      min={filters.startDate || undefined}
                    />
                  </label>
                  <button
                    className="clear-filters-button"
                    type="button"
                    onClick={handleResetFilters}
                    disabled={!hasActiveFilters}
                  >
                    Limpiar filtros
                  </button>
                </div>
                <div className="report-actions">
                  <button
                    className="export-button"
                    type="button"
                    onClick={exportPagosToCSV}
                    disabled={!filteredPagosCount}
                  >
                    Exportar CSV
                  </button>
                  <button
                    className="export-button"
                    type="button"
                    onClick={exportPagosToPDF}
                    disabled={!filteredPagosCount}
                  >
                    Exportar PDF
                  </button>
                </div>
              </div>
              <p className="report-note">
                Mostrando {filteredPagosCount} de {totalPagos} pagos totales
                {hasActiveFilters ? ' (con filtros aplicados)' : ''}.
              </p>
              <div className="report-summary">
                <div className="summary-card">
                  <span className="summary-label">Total recaudado</span>
                  <strong className="summary-value">{formatMonto(resumenGeneral.totalMonto)}</strong>
                </div>
                <div className="summary-card">
                  <span className="summary-label">Pagos registrados</span>
                  <strong className="summary-value">{resumenGeneral.totalPagos}</strong>
                </div>
                <div className="summary-card">
                  <span className="summary-label">Clientes con pago</span>
                  <strong className="summary-value">{resumenGeneral.clientesUnicos}</strong>
                </div>
                <div className="summary-card">
                  <span className="summary-label">Ticket promedio</span>
                  <strong className="summary-value">{formatMonto(resumenGeneral.montoPromedio)}</strong>
                </div>
              </div>
              <p className="report-note">
                Último pago registrado: {resumenGeneral.ultimoPagoLabel}
              </p>
              <div className="report-grid">
                <div className="report-block">
                  <h3>Pagos por fecha</h3>
                  <p className="report-description">
                    Totales diarios y promedio de pago para monitorear la recaudación.
                  </p>
                  <div className="table">
                    <div className="table-header">
                      <span>Fecha</span>
                      <span>Pagos</span>
                      <span>Total recaudado</span>
                      <span>Ticket promedio</span>
                    </div>
                    {pagosPorFecha.map((entry) => (
                      <div className="table-row" key={`${entry.fecha}-${entry.timestamp}`}>
                        <span>{entry.fecha}</span>
                        <span>{entry.totalPagos}</span>
                        <span>{formatMonto(entry.totalMonto)}</span>
                        <span>{formatMonto(entry.montoPromedio)}</span>
                      </div>
                    ))}
                  </div>
                </div>
                <div className="report-block">
                  <h3>Pagos por cliente</h3>
                  <p className="report-description">
                    Ranking de clientes según el monto total y su frecuencia de pago.
                  </p>
                  <div className="table">
                    <div className="table-header">
                      <span>Cliente</span>
                      <span>Pagos</span>
                      <span>Total</span>
                      <span>Último pago</span>
                    </div>
                    {pagosPorCliente.map((entry) => (
                      <div className="table-row" key={entry.clienteId}>
                        <span>
                          {entry.displayName}
                          {entry.codigoCliente && <small>Código: {entry.codigoCliente}</small>}
                          {entry.email && <small>{entry.email}</small>}
                        </span>
                        <span>{entry.totalPagos}</span>
                        <span>{formatMonto(entry.totalMonto)}</span>
                        <span>{entry.ultimoPagoLabel}</span>
                      </div>
                    ))}
                  </div>
                </div>
                <div className="report-block">
                  <h3>Clientes con pago por mes</h3>
                  <p className="report-description">
                    Evolución mensual de la recaudación y clientes que realizaron pagos.
                  </p>
                  <div className="table">
                    <div className="table-header">
                      <span>Mes</span>
                      <span>Clientes</span>
                      <span>Pagos</span>
                      <span>Total recaudado</span>
                    </div>
                    {pagosPorMes.map((entry) => (
                      <div className="table-row" key={`${entry.mes}-${entry.timestamp}`}>
                        <span>{entry.mes}</span>
                        <span>{entry.clientesUnicos}</span>
                        <span>{entry.totalPagos}</span>
                        <span>{formatMonto(entry.totalMonto)}</span>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            </>
          )}
        </section>
      )}
      {activeTab === 'reportesFacturas' && (
        <section className="dashboard-section">
          <h2>Reportes de facturas</h2>
          {loadingFacturas ? (
            <div className="loading">Generando reportes…</div>
          ) : errorFacturas ? (
            <div className="error">Error al obtener facturas: {errorFacturas.message}</div>
          ) : totalFacturas === 0 ? (
            <p className="empty-state">No hay facturas registradas para generar reportes.</p>
          ) : filteredFacturasCount === 0 ? (
            <p className="empty-state">
              No hay facturas que coincidan con los filtros aplicados. Ajusta los filtros o
              restablece la búsqueda.
            </p>
          ) : (
            <>
              <div className="report-controls">
                <div className="report-filters">
                  <label className="filter-control">
                    <span>Cliente</span>
                    <select
                      value={facturasFilters.clienteId}
                      onChange={handleFacturaClienteFilterChange}
                    >
                      <option value="todos">Todos</option>
                      {clienteOptions.map((option) => (
                        <option key={option.value} value={option.value}>
                          {option.label}
                        </option>
                      ))}
                    </select>
                  </label>
                  <label className="filter-control">
                    <span>Estado</span>
                    <select value={facturasFilters.estado} onChange={handleFacturaEstadoFilterChange}>
                      <option value="todos">Todos</option>
                      {estadoOptions.map((estado) => (
                        <option key={estado} value={estado}>
                          {estado}
                        </option>
                      ))}
                    </select>
                  </label>
                  <label className="filter-control">
                    <span>Desde</span>
                    <input
                      type="date"
                      value={facturasFilters.startDate}
                      onChange={handleFacturaDateFilterChange('startDate')}
                      max={facturasFilters.endDate || undefined}
                    />
                  </label>
                  <label className="filter-control">
                    <span>Hasta</span>
                    <input
                      type="date"
                      value={facturasFilters.endDate}
                      onChange={handleFacturaDateFilterChange('endDate')}
                      min={facturasFilters.startDate || undefined}
                    />
                  </label>
                  <button
                    className="clear-filters-button"
                    type="button"
                    onClick={handleResetFacturasFilters}
                    disabled={!hasActiveFacturasFilters}
                  >
                    Limpiar filtros
                  </button>
                </div>
                <div className="report-actions">
                  <button
                    className="export-button"
                    type="button"
                    onClick={exportFacturasToCSV}
                    disabled={!filteredFacturasCount}
                  >
                    Exportar CSV
                  </button>
                  <button
                    className="export-button"
                    type="button"
                    onClick={exportFacturasToPDF}
                    disabled={!filteredFacturasCount}
                  >
                    Exportar PDF
                  </button>
                </div>
              </div>
              <p className="report-note">
                Mostrando {filteredFacturasCount} de {totalFacturas} facturas totales
                {hasActiveFacturasFilters ? ' (con filtros aplicados)' : ''}.
              </p>
              <div className="report-summary">
                <div className="summary-card">
                  <span className="summary-label">Total facturado</span>
                  <strong className="summary-value">{formatMonto(facturasResumen.totalMonto)}</strong>
                </div>
                <div className="summary-card">
                  <span className="summary-label">Facturas emitidas</span>
                  <strong className="summary-value">{facturasResumen.totalFacturas}</strong>
                </div>
                <div className="summary-card">
                  <span className="summary-label">Clientes con factura</span>
                  <strong className="summary-value">{facturasResumen.clientesUnicos}</strong>
                </div>
                <div className="summary-card">
                  <span className="summary-label">Ticket promedio</span>
                  <strong className="summary-value">
                    {formatMonto(facturasResumen.montoPromedio)}
                  </strong>
                </div>
              </div>
              <p className="report-note">
                Última factura registrada: {facturasResumen.ultimaFacturaLabel}
              </p>
              <div className="report-grid">
                <div className="report-block">
                  <h3>Facturas por fecha</h3>
                  <p className="report-description">
                    Evolución diaria del monto facturado y cantidad de documentos emitidos.
                  </p>
                  <div className="table">
                    <div className="table-header">
                      <span>Fecha</span>
                      <span>Facturas</span>
                      <span>Total facturado</span>
                      <span>Ticket promedio</span>
                    </div>
                    {facturasPorFecha.map((entry) => (
                      <div className="table-row" key={`${entry.fecha}-${entry.timestamp}`}>
                        <span>{entry.fecha}</span>
                        <span>{entry.totalFacturas}</span>
                        <span>{formatMonto(entry.totalMonto)}</span>
                        <span>{formatMonto(entry.montoPromedio)}</span>
                      </div>
                    ))}
                  </div>
                </div>
                <div className="report-block">
                  <h3>Facturas por cliente</h3>
                  <p className="report-description">
                    Clientes ordenados por monto facturado y fecha de la última factura.
                  </p>
                  <div className="table">
                    <div className="table-header">
                      <span>Cliente</span>
                      <span>Facturas</span>
                      <span>Total</span>
                      <span>Última factura</span>
                    </div>
                    {facturasPorCliente.map((entry) => (
                      <div className="table-row" key={entry.clienteId}>
                        <span>
                          {entry.displayName}
                          {entry.codigoCliente && <small>Código: {entry.codigoCliente}</small>}
                          {entry.email && <small>{entry.email}</small>}
                        </span>
                        <span>{entry.totalFacturas}</span>
                        <span>{formatMonto(entry.totalMonto)}</span>
                        <span>{entry.ultimaFacturaLabel}</span>
                      </div>
                    ))}
                  </div>
                </div>
                <div className="report-block">
                  <h3>Estado de facturas</h3>
                  <p className="report-description">
                    Distribución por estado para monitorear pendientes y facturas pagadas.
                  </p>
                  <div className="table">
                    <div className="table-header">
                      <span>Estado</span>
                      <span>Facturas</span>
                      <span>Total facturado</span>
                      <span>Ticket promedio</span>
                    </div>
                    {facturasPorEstado.map((entry) => (
                      <div className="table-row" key={entry.estado}>
                        <span>{entry.estado}</span>
                        <span>{entry.totalFacturas}</span>
                        <span>{formatMonto(entry.totalMonto)}</span>
                        <span>
                          {formatMonto(
                            entry.totalFacturas > 0 ? entry.totalMonto / entry.totalFacturas : 0,
                          )}
                        </span>
                      </div>
                    ))}
                  </div>
                </div>
              </div>
            </>
          )}
        </section>
      )}
      {activeTab === 'consultasInteligentes' && (
        <ConsultasInteligentes
          session={session}
          GENERAR_REPORTE={GENERAR_REPORTE}
        />
      )}
      {activeTab === 'dashboardVisual' && (
        <section className="dashboard-section">
          <h2>Dashboard Visual</h2>
          <DashboardGraphics
            resumenGeneral={resumenGeneral}
            pagosPorMes={pagosPorMes}
            pagosPorCliente={pagosPorCliente}
            facturasPorEstado={facturasPorEstado}
            facturasResumen={facturasResumen}
            pagosPorFecha={pagosPorFecha}
            facturasPorFecha={facturasPorFecha}
            clientes={clientes}
            facturas={facturas}
          />
        </section>
      )}
      {recargaModalCliente && (
        <div className="modal-overlay">
          <div className="modal-card">
            <button className="modal-close" type="button" onClick={cerrarRecargaModal}>
              ×
            </button>
            <h3>Recargar saldo</h3>
            <p>
              Cliente: <strong>{recargaModalCliente.usuario?.nombre}</strong> (
              {recargaModalCliente.codigoCliente})
            </p>
            <form className="modal-form" onSubmit={handleRecargaSubmit}>
              <label>
                Monto a recargar (S/)
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={recargaMonto}
                  onChange={(event) => setRecargaMonto(event.target.value)}
                  placeholder="0.00"
                  required
                />
              </label>
              <div className="modal-actions">
                <button type="button" className="secondary-button" onClick={cerrarRecargaModal}>
                  Cancelar
                </button>
                <button type="submit" disabled={loadingRecarga}>
                  {loadingRecarga ? 'Procesando…' : 'Confirmar recarga'}
                </button>
              </div>
            </form>
            {recargaFeedback.message && (
              <div className={recargaFeedback.type === 'success' ? 'success' : 'error'}>
                {recargaFeedback.message}
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}