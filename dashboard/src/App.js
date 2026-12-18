import React, { useState, useEffect } from 'react';
import axios from 'axios';
import {
  LineChart, Line, XAxis, YAxis, CartesianGrid, Tooltip, ResponsiveContainer,
  BarChart, Bar, Cell, PieChart, Pie, Sector
} from 'recharts';
import { format, subMinutes, subHours } from 'date-fns';

const API_BASE = '/api/v1';

const COLORS = {
  ERROR: '#ef4444',
  WARN: '#f59e0b',
  INFO: '#3b82f6',
  DEBUG: '#6366f1',
  TRACE: '#8b5cf6',
  FATAL: '#7c2d12'
};

function Dashboard() {
  const [logs, setLogs] = useState([]);
  const [errorSummary, setErrorSummary] = useState([]);
  const [sourceSummary, setSourceSummary] = useState([]);
  const [traceId, setTraceId] = useState('');
  const [traceLogs, setTraceLogs] = useState([]);
  const [loading, setLoading] = useState(false);
  const [timeRange, setTimeRange] = useState('1h');
  const [liveMetrics, setLiveMetrics] = useState({});

  const fetchLiveMetrics = async () => {
    try {
      const [ingestionRes, processingRes] = await Promise.all([
        axios.get(`${API_BASE}/logs/health`),
        axios.get(`${API_BASE}/processing/logs?page=0&size=1`)
      ]);
      setLiveMetrics({
        ingestion: ingestionRes.data,
        processing: processingRes.data
      });
    } catch (e) {
      console.error('Live metrics fetch failed', e);
    }
  };

  const fetchRecentLogs = async () => {
    setLoading(true);
    try {
      const res = await axios.get(`${API_BASE}/search`, {
        params: { q: '', page: 0, size: 50, from: subHours(new Date(), timeRange === '1h' ? 1 : timeRange === '6h' ? 6 : 24).toISOString() }
      });
      setLogs(res.data.results || []);
    } catch (e) {
      console.error('Logs fetch failed', e);
    } finally {
      setLoading(false);
    }
  };

  const fetchErrorSummary = async () => {
    try {
      const hours = timeRange === '1h' ? 1 : timeRange === '6h' ? 6 : 24;
      const res = await axios.get(`${API_BASE}/processing/errors/summary`, { params: { hours } });
      setErrorSummary(res.data);
    } catch (e) {
      console.error('Error summary fetch failed', e);
    }
  };

  const fetchSourceSummary = async () => {
    try {
      const hours = timeRange === '1h' ? 1 : timeRange === '6h' ? 6 : 24;
      const res = await axios.get(`${API_BASE}/processing/sources/summary`, { params: { hours } });
      setSourceSummary(res.data);
    } catch (e) {
      console.error('Source summary fetch failed', e);
    }
  };

  const fetchTrace = async () => {
    if (!traceId.trim()) return;
    setLoading(true);
    try {
      const res = await axios.get(`${API_BASE}/search/trace/${traceId}`);
      setTraceLogs(res.data);
    } catch (e) {
      console.error('Trace fetch failed', e);
      setTraceLogs([]);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchLiveMetrics();
    fetchRecentLogs();
    fetchErrorSummary();
    fetchSourceSummary();
    const interval = setInterval(fetchLiveMetrics, 10000);
    return () => clearInterval(interval);
  }, [timeRange]);

  const levelChartData = errorSummary.map(e => ({
    level: e.error_type || e.level,
    count: Number(e.count),
    fill: COLORS[e.error_type || e.level] || '#64748b'
  }));

  const sourceChartData = sourceSummary.map(s => ({
    source: s.source,
    count: Number(s.count)
  }));

  return (
    <div style={{ minHeight: '100vh', background: '#0f172a', padding: '24px' }}>
      <header style={{ marginBottom: '24px', display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '16px' }}>
        <h1 style={{ fontSize: '28px', fontWeight: 600, color: '#f8fafc' }}>Distributed Log Analytics</h1>
        <div style={{ display: 'flex', gap: '8px', alignItems: 'center' }}>
          <select value={timeRange} onChange={e => setTimeRange(e.target.value)} style={{ padding: '8px 12px', borderRadius: '6px', background: '#1e293b', color: '#e2e8f0', border: '1px solid #334155' }}>
            <option value="1h">Last 1 hour</option>
            <option value="6h">Last 6 hours</option>
            <option value="24h">Last 24 hours</option>
          </select>
        </div>
      </header>

      <section style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '16px', marginBottom: '24px' }}>
        <MetricCard title="Ingestion Rate" value={liveMetrics.ingestion?.status || '—'} sub="Service: UP" />
        <MetricCard title="Processing" value={liveMetrics.processing?.status || '—'} sub="Consumers: active" />
        <MetricCard title="Total Logs (window)" value={logs.length} sub={`Time range: ${timeRange}`} />
        <MetricCard title="Errors" value={levelChartData.reduce((a,b)=>a+b.count,0)} sub="Error + Fatal levels" />
      </section>

      <section style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(400px, 1fr))', gap: '24px', marginBottom: '24px' }}>
        <Card title="Error Breakdown by Level">
          {levelChartData.length > 0 ? (
            <ResponsiveContainer width="100%" height={300}>
              <PieChart>
                <Pie
                  data={levelChartData}
                  cx="50%" cy="50%"
                  innerRadius={60}
                  outerRadius={100}
                  fill="#8884d8"
                  paddingAngle={2}
                  dataKey="count"
                  nameKey="level"
                  label={({ level, count, percent }) => `${level}: ${count} (${(percent * 100).toFixed(1)}%)`}
                >
                  {levelChartData.map((entry, i) => <Cell key={`cell-${i}`} fill={entry.fill} />)}
                </Pie>
                <Tooltip formatter={(v) => [v, 'events']} />
              </PieChart>
            </ResponsiveContainer>
          ) : (
            <div style={{ textAlign: 'center', color: '#64748b', padding: '40px' }}>No error data</div>
          )}
        </Card>

        <Card title="Top Sources by Volume">
          {sourceChartData.length > 0 ? (
            <ResponsiveContainer width="100%" height={300}>
              <BarChart data={sourceChartData} layout="vertical">
                <CartesianGrid strokeDasharray="3 3" stroke="#1e293b" />
                <XAxis type="number" stroke="#64748b" />
                <YAxis type="category" dataKey="source" width={120} stroke="#64748b" />
                <Tooltip formatter={(v) => [v, 'events']} contentStyle={{ background: '#1e293b', border: '1px solid #334155' }} />
                <Bar dataKey="count" fill="#3b82f6" radius={[0, 4, 4, 0]} />
              </BarChart>
            </ResponsiveContainer>
          ) : (
            <div style={{ textAlign: 'center', color: '#64748b', padding: '40px' }}>No source data</div>
          )}
        </Card>
      </section>

      <section style={{ marginBottom: '24px' }}>
        <Card title="Distributed Trace Lookup" style={{ maxWidth: '800px' }}>
          <div style={{ display: 'flex', gap: '12px', flexWrap: 'wrap', marginBottom: '16px' }}>
            <input
              type="text"
              placeholder="Enter trace ID (32-char hex)..."
              value={traceId}
              onChange={e => setTraceId(e.target.value)}
              style={{ flex: 1, minWidth: '280px', padding: '10px 12px', borderRadius: '6px', background: '#1e293b', color: '#e2e8f0', border: '1px solid #334155', fontFamily: 'monospace' }}
            />
            <button onClick={fetchTrace} disabled={loading || !traceId.trim()} style={{ padding: '10px 20px', borderRadius: '6px', background: '#3b82f6', color: 'white', border: 'none', cursor: loading || !traceId.trim() ? 'not-allowed' : 'pointer', opacity: loading || !traceId.trim() ? 0.6 : 1 }}>
              {loading ? 'Loading...' : 'Lookup Trace'}
            </button>
          </div>
          {traceLogs.length > 0 && (
            <div style={{ maxHeight: '400px', overflow: 'auto' }}>
              <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '13px' }}>
                <thead>
                  <tr style={{ background: '#1e293b', position: 'sticky', top: 0 }}>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Time</th>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Level</th>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Source</th>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Logger</th>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Message</th>
                  </tr>
                </thead>
                <tbody>
                  {traceLogs.map((log, i) => (
                    <tr key={i} style={{ borderBottom: '1px solid #1e293b' }}>
                      <td style={{ padding: '8px', color: '#94a3b8', fontFamily: 'monospace' }}>{format(new Date(log.timestamp), 'HH:mm:ss.SSS')}</td>
                      <td style={{ padding: '8px' }}><span style={{ display: 'inline-block', padding: '2px 8px', borderRadius: '4px', background: COLORS[log.level] || '#64748b', color: 'white', fontSize: '11px', fontWeight: 600 }}>{log.level}</span></td>
                      <td style={{ padding: '8px', color: '#94a3b8' }}>{log.source}</td>
                      <td style={{ padding: '8px', color: '#94a3b8', fontFamily: 'monospace', fontSize: '12px' }}>{log.logger}</td>
                      <td style={{ padding: '8px', maxWidth: '500px', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{log.message}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Card>
      </section>

      <section>
        <Card title="Recent Logs">
          {loading ? (
            <div style={{ textAlign: 'center', color: '#64748b', padding: '40px' }}>Loading...</div>
          ) : logs.length > 0 ? (
            <div style={{ maxHeight: '400px', overflow: 'auto' }}>
              <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: '13px' }}>
                <thead>
                  <tr style={{ background: '#1e293b', position: 'sticky', top: 0 }}>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Time</th>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Level</th>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Source</th>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Trace ID</th>
                    <th style={{ padding: '8px', textAlign: 'left', borderBottom: '1px solid #334155' }}>Message</th>
                  </tr>
                </thead>
                <tbody>
                  {logs.slice(0, 100).map((log, i) => (
                    <tr key={i} style={{ borderBottom: '1px solid #1e293b' }}>
                      <td style={{ padding: '8px', color: '#94a3b8', fontFamily: 'monospace' }}>{format(new Date(log.timestamp), 'HH:mm:ss.SSS')}</td>
                      <td style={{ padding: '8px' }}><span style={{ display: 'inline-block', padding: '2px 8px', borderRadius: '4px', background: COLORS[log.level] || '#64748b', color: 'white', fontSize: '11px', fontWeight: 600 }}>{log.level}</span></td>
                      <td style={{ padding: '8px', color: '#94a3b8' }}>{log.source}</td>
                      <td style={{ padding: '8px', color: '#94a3b8', fontFamily: 'monospace', fontSize: '11px' }}>{log.trace_id?.slice(0, 8) || '—'}</td>
                      <td style={{ padding: '8px', maxWidth: '500px', overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>{log.message}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <div style={{ textAlign: 'center', color: '#64748b', padding: '40px' }}>No logs in this time range</div>
          )}
        </Card>
      </section>
    </div>
  );
}

function Card({ title, children, style }) {
  return (
    <div style={{ ...style, background: '#1e293b', border: '1px solid #334155', borderRadius: '12px', padding: '20px' }}>
      <h2 style={{ fontSize: '16px', fontWeight: 600, color: '#f8fafc', marginBottom: '16px' }}>{title}</h2>
      {children}
    </div>
  );
}

function MetricCard({ title, value, sub }) {
  return (
    <div style={{ background: '#1e293b', border: '1px solid #334155', borderRadius: '12px', padding: '20px' }}>
      <div style={{ fontSize: '13px', color: '#94a3b8', marginBottom: '4px' }}>{title}</div>
      <div style={{ fontSize: '28px', fontWeight: 700, color: '#f8fafc' }}>{value}</div>
      <div style={{ fontSize: '12px', color: '#64748b', marginTop: '4px' }}>{sub}</div>
    </div>
  );
}

export default Dashboard;
