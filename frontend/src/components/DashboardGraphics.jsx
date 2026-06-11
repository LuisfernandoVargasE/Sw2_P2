import { useMemo } from 'react';
import {
  LineChart,
  Line,
  BarChart,
  Bar,
  PieChart,
  Pie,
  Cell,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  Legend,
  ResponsiveContainer,
  AreaChart,
  Area,
} from 'recharts';
import './DashboardGraphics.css';

export function DashboardGraphics({
  resumenGeneral,
  pagosPorMes,
  pagosPorCliente,
  facturasPorEstado,
  facturasResumen,
  pagosPorFecha,
  facturasPorFecha,
  clientes,
  facturas,
}) {
  const formatMonto = (monto) =>
    typeof monto === 'number' && Number.isFinite(monto) ? `$${monto.toFixed(2)}` : '—';

  const clientesCreados = useMemo(() => {
    if (!clientes || clientes.length === 0) return 0;
    const ahora = new Date();
    const hace30Dias = new Date(ahora.getTime() - 30 * 24 * 60 * 60 * 1000);
    return clientes.filter((cliente) => {
      if (!cliente.createdAt) return false;
      const fecha = new Date(cliente.createdAt);
      return fecha >= hace30Dias;
    }).length;
  }, [clientes]);

  const facturasResumenCalculado = useMemo(() => {
    if (!facturasPorEstado || facturasPorEstado.length === 0) {
      return {
        promedioPagadas: 0,
        promedioPendientes: 0,
        totalPagadas: 0,
        totalPendientes: 0,
      };
    }

    let totalPagadas = 0;
    let totalPendientes = 0;
    let cantidadPagadas = 0;
    let cantidadPendientes = 0;

    facturasPorEstado.forEach((item) => {
      if (item.estado.toLowerCase() === 'pagada') {
        totalPagadas += item.totalMonto || 0;
        cantidadPagadas += item.totalFacturas || 0;
      } else if (item.estado.toLowerCase() === 'pendiente') {
        totalPendientes += item.totalMonto || 0;
        cantidadPendientes += item.totalFacturas || 0;
      }
    });

    return {
      promedioPagadas: cantidadPagadas > 0 ? totalPagadas / cantidadPagadas : 0,
      promedioPendientes: cantidadPendientes > 0 ? totalPendientes / cantidadPendientes : 0,
      totalPagadas,
      totalPendientes,
    };
  }, [facturasPorEstado]);

  const COLORS = ['#2563eb', '#16a34a', '#ea580c', '#dc2626', '#7c3aed', '#0891b2'];

  const topClientesData = useMemo(() => {
    if (!pagosPorCliente || pagosPorCliente.length === 0) return [];
    return pagosPorCliente.slice(0, 5).map((item) => ({
      nombre: item.displayName?.substring(0, 15) || 'Sin nombre',
      monto: item.totalMonto || 0,
      pagos: item.totalPagos || 0,
    }));
  }, [pagosPorCliente]);

  const tendenciaData = useMemo(() => {
    if (!pagosPorFecha || !facturasPorFecha) return [];

    const mapa = new Map();

    pagosPorFecha.forEach((pago) => {
      const key = pago.fecha;
      const entry = mapa.get(key) || { fecha: pago.fecha, pagos: 0, facturas: 0 };
      entry.pagos = (pago.totalMonto || 0);
      mapa.set(key, entry);
    });

    facturasPorFecha.forEach((factura) => {
      const key = factura.fecha;
      const entry = mapa.get(key) || { fecha: factura.fecha, pagos: 0, facturas: 0 };
      entry.facturas = (factura.totalMonto || 0);
      mapa.set(key, entry);
    });

    return Array.from(mapa.values()).sort(
      (a, b) => new Date(b.fecha) - new Date(a.fecha)
    ).slice(0, 10);
  }, [pagosPorFecha, facturasPorFecha]);

  const estadoData = useMemo(() => {
    if (!facturasPorEstado || facturasPorEstado.length === 0) return [];
    return facturasPorEstado.map((item) => ({
      name: item.estado,
      value: item.totalFacturas || 0,
      monto: item.totalMonto || 0,
    }));
  }, [facturasPorEstado]);

  const mesData = useMemo(() => {
    if (!pagosPorMes || pagosPorMes.length === 0) return [];
    return pagosPorMes.slice(0, 6).reverse().map((item) => ({
      mes: item.mes,
      ingresos: item.totalMonto || 0,
      clientes: item.clientesUnicos || 0,
    }));
  }, [pagosPorMes]);

  const topClientesComparativaData = useMemo(() => {
    if (!pagosPorCliente || pagosPorCliente.length === 0) return [];
    return pagosPorCliente.slice(0, 5).map((item) => ({
      nombre: item.displayName?.substring(0, 12) || 'Sin nombre',
      pagado: item.totalMonto || 0,
    }));
  }, [pagosPorCliente]);

  return (
    <div className="dashboard-graphics">
      <div className="kpi-grid">
        <div className="kpi-card">
          <div className="kpi-label">Total de ingresos</div>
          <div className="kpi-value">{formatMonto(resumenGeneral.totalMonto)}</div>
          <div className="kpi-meta">{resumenGeneral.totalPagos} pagos registrados</div>
        </div>

        <div className="kpi-card">
          <div className="kpi-label">Nuevos clientes (30 días)</div>
          <div className="kpi-value">{clientesCreados}</div>
          <div className="kpi-meta">Total de clientes: {clientes?.length || 0}</div>
        </div>

        <div className="kpi-card">
          <div className="kpi-label">Monto total de facturas pendientes</div>
          <div className="kpi-value">{formatMonto(facturasResumenCalculado.totalPendientes)}</div>
          <div className="kpi-meta">{facturasResumenCalculado.totalPendientes > 0 ? 'Por cobrar' : 'Sin pendientes'}</div>
        </div>

        <div className="kpi-card">
          <div className="kpi-label">Promedio facturas pagadas</div>
          <div className="kpi-value">{formatMonto(facturasResumenCalculado.promedioPagadas)}</div>
          <div className="kpi-meta">{facturasResumenCalculado.totalPagadas > 0 ? 'Datos disponibles' : 'Sin datos'}</div>
        </div>

        <div className="kpi-card">
          <div className="kpi-label">Promedio facturas pendientes</div>
          <div className="kpi-value">{formatMonto(facturasResumenCalculado.promedioPendientes)}</div>
          <div className="kpi-meta">{facturasResumenCalculado.totalPendientes > 0 ? 'Datos disponibles' : 'Sin datos'}</div>
        </div>
      </div>

      <div className="charts-grid">
        <div className="chart-card">
          <h3>Evolución de ingresos por mes</h3>
          {mesData.length > 0 ? (
            <ResponsiveContainer width="100%" height={300}>
              <LineChart data={mesData}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="mes" angle={-45} textAnchor="end" height={60} />
                <YAxis />
                <Tooltip formatter={(value) => formatMonto(value)} />
                <Legend />
                <Line
                  type="monotone"
                  dataKey="ingresos"
                  stroke="#2563eb"
                  strokeWidth={2}
                  name="Ingresos"
                />
              </LineChart>
            </ResponsiveContainer>
          ) : (
            <p className="chart-empty">No hay datos disponibles</p>
          )}
        </div>

        <div className="chart-card">
          <h3>Top 5 clientes por ingresos</h3>
          {topClientesData.length > 0 ? (
            <ResponsiveContainer width="100%" height={300}>
              <BarChart data={topClientesData}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="nombre" angle={-45} textAnchor="end" height={60} />
                <YAxis />
                <Tooltip formatter={(value) => formatMonto(value)} />
                <Bar dataKey="monto" fill="#16a34a" name="Monto pagado" />
              </BarChart>
            </ResponsiveContainer>
          ) : (
            <p className="chart-empty">No hay datos disponibles</p>
          )}
        </div>

        <div className="chart-card">
          <h3>Distribución de facturas por estado</h3>
          {estadoData.length > 0 ? (
            <ResponsiveContainer width="100%" height={300}>
              <PieChart>
                <Pie
                  data={estadoData}
                  cx="50%"
                  cy="50%"
                  labelLine={false}
                  label={({ name, value }) => `${name}: ${value}`}
                  outerRadius={80}
                  fill="#8884d8"
                  dataKey="value"
                >
                  {estadoData.map((entry, index) => (
                    <Cell key={`cell-${index}`} fill={COLORS[index % COLORS.length]} />
                  ))}
                </Pie>
                <Tooltip formatter={(value) => `${value} facturas`} />
              </PieChart>
            </ResponsiveContainer>
          ) : (
            <p className="chart-empty">No hay datos disponibles</p>
          )}
        </div>

        <div className="chart-card">
          <h3>Tendencia diaria: Pagos vs Facturas</h3>
          {tendenciaData.length > 0 ? (
            <ResponsiveContainer width="100%" height={300}>
              <AreaChart data={tendenciaData}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="fecha" angle={-45} textAnchor="end" height={60} />
                <YAxis />
                <Tooltip formatter={(value) => formatMonto(value)} />
                <Legend />
                <Area
                  type="monotone"
                  dataKey="pagos"
                  fill="#3b82f6"
                  stroke="#2563eb"
                  name="Pagos recaudados"
                />
                <Area
                  type="monotone"
                  dataKey="facturas"
                  fill="#fbbf24"
                  stroke="#f59e0b"
                  name="Facturas emitidas"
                />
              </AreaChart>
            </ResponsiveContainer>
          ) : (
            <p className="chart-empty">No hay datos disponibles</p>
          )}
        </div>

        <div className="chart-card">
          <h3>Monto total pagado por cliente (Top 5)</h3>
          {topClientesComparativaData.length > 0 ? (
            <ResponsiveContainer width="100%" height={300}>
              <BarChart data={topClientesComparativaData}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="nombre" angle={-45} textAnchor="end" height={60} />
                <YAxis />
                <Tooltip formatter={(value) => formatMonto(value)} />
                <Bar dataKey="pagado" fill="#0891b2" name="Total pagado" />
              </BarChart>
            </ResponsiveContainer>
          ) : (
            <p className="chart-empty">No hay datos disponibles</p>
          )}
        </div>
      </div>
    </div>
  );
}
