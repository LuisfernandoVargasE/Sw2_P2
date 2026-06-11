import { useState } from 'react';
import { useLazyQuery } from '@apollo/client/react';
import jsPDF from 'jspdf';
import autoTable from 'jspdf-autotable';
import '../App.css';

/**
 * Componente de Consultas Inteligentes
 * Permite generar reportes dinámicos mediante consultas en lenguaje natural
 */
export function ConsultasInteligentes({ session, GENERAR_REPORTE }) {
  const [consulta, setConsulta] = useState('');
  const [tipoReporte, setTipoReporte] = useState('');
  const [parametros] = useState('');
  const [formato, setFormato] = useState('json');
  const [ejecutarConsulta, { data, loading, error }] = useLazyQuery(GENERAR_REPORTE);

  const consultasEjemplo = [
    'mostrar clientes que no han pagado',
    'usuarios activos',
    'clientes con facturas pendientes',
    'facturas pagadas',
    'pagos del mes',
    'usuarios inactivos',
    'clientes con morosidad',
    'facturas vencidas',
  ];

  const handleEjecutarConsulta = () => {
    if (!consulta.trim()) {
      alert('Por favor ingresa una consulta');
      return;
    }

    ejecutarConsulta({
      variables: {
        consulta: consulta.trim(),
        tipoReporte: tipoReporte || null,
        parametros: parametros || null,
        formato: formato || 'json',
        usuarioEmail: session?.email || '',
      },
    });
  };

  const handleEjemploClick = (ejemplo) => {
    setConsulta(ejemplo);
  };

  const handleExportarPDF = () => {
    if (!data?.generarReporte?.datos) {
      alert('No hay datos para exportar');
      return;
    }

    try {
      const resultado = data.generarReporte;
      const datos = JSON.parse(resultado.datos);
      
      if (!Array.isArray(datos) || datos.length === 0) {
        alert('No hay datos para exportar');
        return;
      }

      const fecha = new Date().toISOString().split('T')[0];
      const doc = new jsPDF({ orientation: 'landscape' });
      
      doc.setFontSize(16);
      doc.text('Reporte Dinámico', 14, 20);
      doc.setFontSize(11);
      doc.text(`Generado: ${new Date().toLocaleString('es-ES')}`, 14, 30);
      doc.text(`Consulta: ${resultado.consultaOriginal}`, 14, 38);
      doc.text(`Interpretada: ${resultado.consultaInterpretada}`, 14, 46);

      // Obtener las claves de los datos
      const claves = Object.keys(datos[0]);
      
      // Crear tabla con los datos
      const tablaDatos = datos.map((item) => {
        return claves.map((clave) => {
          const valor = item[clave];
          return valor != null ? String(valor) : '';
        });
      });

      autoTable(doc, {
        startY: 56,
        head: [claves],
        body: tablaDatos,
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

      doc.save(`reporte-dinamico-${fecha}.pdf`);
    } catch (error) {
      console.error('Error al exportar PDF:', error);
      alert('Error al exportar el PDF: ' + error.message);
    }
  };

  const formatMonto = (valor) => {
    if (valor == null || isNaN(valor)) return 'S/ 0.00';
    return `S/ ${Number(valor).toFixed(2)}`;
  };

  return (
    <section className="dashboard-section">
      <h2>🔍 Consultas Inteligentes</h2>
      <p className="report-note">
        Genera reportes dinámicos mediante consultas en lenguaje natural.
        El sistema interpreta tu consulta y genera un reporte personalizado.
      </p>

      <div className="report-controls" style={{ marginBottom: '20px' }}>
        <div className="report-filters" style={{ flexDirection: 'column', gap: '15px' }}>
          <label className="filter-control" style={{ width: '100%' }}>
            <span>Consulta en lenguaje natural</span>
            <textarea
              value={consulta}
              onChange={(e) => setConsulta(e.target.value)}
              placeholder="Ejemplo: mostrar clientes que no han pagado"
              rows="3"
              style={{
                width: '100%',
                padding: '10px',
                borderRadius: '8px',
                border: '1px solid #ddd',
                fontSize: '14px',
              }}
            />
          </label>

          <div style={{ display: 'flex', gap: '15px', flexWrap: 'wrap' }}>
            <label className="filter-control">
              <span>Tipo de reporte (opcional)</span>
              <select
                value={tipoReporte}
                onChange={(e) => setTipoReporte(e.target.value)}
                style={{ width: '200px' }}
              >
                <option value="">Auto-detectar</option>
                <option value="usuarios">Usuarios</option>
                <option value="clientes">Clientes</option>
                <option value="facturas">Facturas</option>
                <option value="pagos">Pagos</option>
                <option value="clientes_sin_pago">Clientes sin pago</option>
                <option value="clientes_morosidad">Clientes con morosidad</option>
              </select>
            </label>

            <label className="filter-control">
              <span>Formato</span>
              <select
                value={formato}
                onChange={(e) => setFormato(e.target.value)}
                style={{ width: '150px' }}
              >
                <option value="json">JSON</option>
                <option value="pdf">PDF</option>
              </select>
            </label>
          </div>

          <div>
            <button
              className="export-button"
              type="button"
              onClick={handleEjecutarConsulta}
              disabled={loading || !consulta.trim()}
              style={{ marginRight: '10px' }}
            >
              {loading ? 'Generando...' : '🚀 Ejecutar Consulta'}
            </button>
            {data?.generarReporte?.exito && (
              <button
                className="export-button"
                type="button"
                onClick={handleExportarPDF}
                style={{ backgroundColor: '#dc2626' }}
              >
                📄 Exportar PDF
              </button>
            )}
          </div>
        </div>
      </div>

      <div style={{ marginBottom: '20px' }}>
        <h3>Ejemplos de consultas:</h3>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '10px', marginTop: '10px' }}>
          {consultasEjemplo.map((ejemplo, index) => (
            <button
              key={index}
              type="button"
              onClick={() => handleEjemploClick(ejemplo)}
              style={{
                padding: '8px 12px',
                borderRadius: '6px',
                border: '1px solid #ddd',
                backgroundColor: '#f9fafb',
                cursor: 'pointer',
                fontSize: '13px',
              }}
              onMouseOver={(e) => {
                e.target.style.backgroundColor = '#e5e7eb';
              }}
              onMouseOut={(e) => {
                e.target.style.backgroundColor = '#f9fafb';
              }}
            >
              {ejemplo}
            </button>
          ))}
        </div>
      </div>

      {loading && (
        <div className="loading" style={{ marginTop: '20px' }}>
          Generando reporte...
        </div>
      )}

      {error && (
        <div className="error" style={{ marginTop: '20px' }}>
          Error al generar el reporte: {error.message}
        </div>
      )}

      {data?.generarReporte && (
        <div style={{ marginTop: '20px' }}>
          {!data.generarReporte.exito ? (
            <div className="error">
              {data.generarReporte.mensaje || 'Error al generar el reporte'}
            </div>
          ) : (
            <>
              <div className="report-summary" style={{ marginBottom: '20px' }}>
                {data.generarReporte.resumen?.total != null && (
                  <div className="summary-card">
                    <span className="summary-label">Total de registros</span>
                    <strong className="summary-value">{data.generarReporte.resumen.total}</strong>
                  </div>
                )}
                {data.generarReporte.resumen?.totalMonto != null && (
                  <div className="summary-card">
                    <span className="summary-label">Total monto</span>
                    <strong className="summary-value">
                      {formatMonto(data.generarReporte.resumen.totalMonto)}
                    </strong>
                  </div>
                )}
              </div>

              <div className="table" style={{ marginTop: '20px' }}>
                <h3>Resultados del reporte:</h3>
                <ReporteTabla datos={data.generarReporte.datos} />
              </div>
            </>
          )}
        </div>
      )}
    </section>
  );
}

/**
 * Componente para mostrar los datos del reporte en una tabla
 */
function ReporteTabla({ datos }) {
  if (!datos) {
    return <p className="empty-state">No hay datos para mostrar</p>;
  }

  try {
    const datosArray = JSON.parse(datos);
    
    if (!Array.isArray(datosArray) || datosArray.length === 0) {
      return <p className="empty-state">No hay datos para mostrar</p>;
    }

    // Obtener las claves de los datos
    const claves = Object.keys(datosArray[0]);

    return (
      <div className="table">
        <div className="table-header">
          {claves.map((clave) => (
            <span key={clave}>{clave}</span>
          ))}
        </div>
        {datosArray.map((item, index) => (
          <div className="table-row" key={index}>
            {claves.map((clave) => (
              <span key={clave}>
                {item[clave] != null ? String(item[clave]) : '—'}
              </span>
            ))}
          </div>
        ))}
      </div>
    );
  } catch (error) {
    return (
      <div className="error">
        Error al procesar los datos: {error.message}
      </div>
    );
  }
}

