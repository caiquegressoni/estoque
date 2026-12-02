import { useEffect, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { request } from '../services/api';

const inputStyle = { width: '100%', padding: '9px 11px', borderRadius: 7, border: '1px solid var(--border-hairline)', background: 'var(--bg-surface-subtle)', color: '#fff', fontSize: 13 };
const today = () => {
  const date = new Date();
  date.setMinutes(date.getMinutes() - date.getTimezoneOffset());
  return date.toISOString().slice(0, 10);
};
const emptyIncoming = () => ({ invoiceNumber: '', series: '1', issuedAt: today(), supplierName: '', items: [{ productId: '', description: '', quantityReceived: 1 }] });
const emptyOutgoing = () => ({ invoiceNumber: '', series: '1', issuedAt: today(), notes: '', items: [{ sourceItemId: '', quantity: 1 }] });

async function readError(response, fallback) {
  const body = await response.json().catch(() => ({}));
  return body.message || fallback;
}

export default function Invoices() {
  const [tab, setTab] = useState('incoming');
  const [products, setProducts] = useState([]);
  const [incoming, setIncoming] = useState([]);
  const [incomingItems, setIncomingItems] = useState([]);
  const [outgoing, setOutgoing] = useState([]);
  const [balances, setBalances] = useState([]);
  const [incomingForm, setIncomingForm] = useState(emptyIncoming);
  const [outgoingForm, setOutgoingForm] = useState(emptyOutgoing);
  const [resolutionForm, setResolutionForm] = useState({ outgoingItemId: '', outcome: 'RETURNED_REPAIRED', quantity: 1, notes: '' });
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [loading, setLoading] = useState(true);

  const load = async () => {
    try {
      const responses = await Promise.all([
        request('/products'), request('/inventory/incoming-invoices'), request('/inventory/incoming-items'),
        request('/inventory/outgoing-invoices'), request('/inventory/balances'),
      ]);
      const failed = responses.find(response => !response.ok);
      if (failed) throw new Error(await readError(failed, 'Não foi possível carregar os registros de estoque.'));
      const [productData, incomingData, itemData, outgoingData, balanceData] = await Promise.all(responses.map(r => r.json()));
      setProducts(productData); setIncoming(incomingData); setIncomingItems(itemData);
      setOutgoing(outgoingData); setBalances(balanceData); setError('');
    } catch (e) {
      setError(e.message || 'Erro ao carregar as notas.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    const initialLoad = window.setTimeout(() => { void load(); }, 0);
    window.addEventListener('stock-updated', load);
    return () => {
      window.clearTimeout(initialLoad);
      window.removeEventListener('stock-updated', load);
    };
  }, []);

  const availableSourceItems = useMemo(() => incomingItems.filter(item => item.releasedForWithdrawal && item.quantityAvailable > 0), [incomingItems]);
  const pendingMaintenanceItems = useMemo(() => outgoing.flatMap(invoice => invoice.items
    .filter(item => item.inMaintenance > 0)
    .map(item => ({ ...item, outgoingNumber: invoice.invoiceNumber, outgoingSeries: invoice.series }))), [outgoing]);

  const updateIncomingItem = (index, field, value) => setIncomingForm(current => ({
    ...current, items: current.items.map((item, itemIndex) => itemIndex === index ? { ...item, [field]: value } : item),
  }));
  const updateOutgoingItem = (index, field, value) => setOutgoingForm(current => ({
    ...current, items: current.items.map((item, itemIndex) => itemIndex === index ? { ...item, [field]: value } : item),
  }));

  const createIncoming = async event => {
    event.preventDefault(); setError(''); setSuccess('');
    const body = { ...incomingForm, items: incomingForm.items.map(item => ({ ...item, productId: Number(item.productId), quantityReceived: Number(item.quantityReceived) })) };
    const response = await request('/inventory/incoming-invoices', { method: 'POST', body: JSON.stringify(body) });
    if (!response.ok) { setError(await readError(response, 'Não foi possível cadastrar a nota de entrada.')); return; }
    setIncomingForm(emptyIncoming()); setSuccess('Nota de entrada registrada. Conclua Registro de Material e Escrituração para liberar saídas.');
    await load(); window.dispatchEvent(new Event('stock-updated'));
  };

  const completeStage = async (invoice, stage) => {
    setError(''); setSuccess('');
    const response = await request(`/inventory/incoming-invoices/${invoice.id}/${stage}`, { method: 'PUT' });
    if (!response.ok) { setError(await readError(response, 'Não foi possível atualizar a etapa da nota.')); return; }
    setSuccess(stage === 'material-registration' ? 'Registro de Material concluído.' : 'Escrituração concluída.');
    await load(); window.dispatchEvent(new Event('stock-updated'));
  };

  const createOutgoing = async event => {
    event.preventDefault(); setError(''); setSuccess('');
    const body = { ...outgoingForm, items: outgoingForm.items.map(item => ({ sourceItemId: Number(item.sourceItemId), quantity: Number(item.quantity) })) };
    const response = await request('/inventory/outgoing-invoices', { method: 'POST', body: JSON.stringify(body) });
    if (!response.ok) { setError(await readError(response, 'Não foi possível registrar a nota de saída.')); return; }
    setOutgoingForm(emptyOutgoing()); setSuccess('Nota de saída registrada; as quantidades foram movidas para Em manutenção.');
    await load(); window.dispatchEvent(new Event('stock-updated'));
  };

  const recordResolution = async event => {
    event.preventDefault(); setError(''); setSuccess('');
    const response = await request('/inventory/maintenance-resolutions', { method: 'POST', body: JSON.stringify({
      ...resolutionForm, outgoingItemId: Number(resolutionForm.outgoingItemId), quantity: Number(resolutionForm.quantity),
    }) });
    if (!response.ok) { setError(await readError(response, 'Não foi possível registrar o desfecho da manutenção.')); return; }
    setSuccess('Desfecho da manutenção registrado.');
    setResolutionForm({ ...resolutionForm, quantity: 1, notes: '' });
    await load(); window.dispatchEvent(new Event('stock-updated'));
  };

  const tabs = [
    ['incoming', 'Notas de entrada'], ['outgoing', 'Notas de saída'],
    ['maintenance', 'Manutenção'], ['balances', 'Saldos por produto'],
  ];

  return <div style={{ maxWidth: 1240, margin: '0 auto' }}>
    <div style={{ marginBottom: 20 }}>
      <h1 style={{ fontSize: 24, color: '#fff' }}>Controle de notas e estoque</h1>
      <p style={{ color: 'var(--text-secondary)', fontSize: 13 }}>Registre as notas e acompanhe saldo por origem, disponibilidade e manutenção.</p>
    </div>
    {error && <div role="alert" style={{ padding: 12, marginBottom: 12, borderRadius: 8, color: '#fecaca', background: 'rgba(244,63,94,.1)' }}>{error}</div>}
    {success && <div role="status" style={{ padding: 12, marginBottom: 12, borderRadius: 8, color: '#a7f3d0', background: 'rgba(16,185,129,.1)' }}>{success}</div>}
    <div style={{ display: 'flex', gap: 7, flexWrap: 'wrap', marginBottom: 18 }}>
      {tabs.map(([id, label]) => <button key={id} className={tab === id ? 'btn-primary' : 'btn-ghost'} onClick={() => setTab(id)}>{label}</button>)}
    </div>

    {loading ? <div className="glass-card" style={{ padding: 28, color: 'var(--text-secondary)' }}>Carregando registros…</div> : <>
      {tab === 'incoming' && <div style={{ display: 'grid', gridTemplateColumns: 'minmax(300px, .8fr) minmax(400px, 1.2fr)', gap: 16, alignItems: 'start' }}>
        <form className="glass-card" onSubmit={createIncoming} style={{ padding: 18, display: 'grid', gap: 12 }}>
          <h2 style={{ fontSize: 16 }}>Registrar nota de entrada</h2>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 100px', gap: 8 }}>
            <label>Número *<input required value={incomingForm.invoiceNumber} onChange={e => setIncomingForm({ ...incomingForm, invoiceNumber: e.target.value })} style={inputStyle} /></label>
            <label>Série *<input required value={incomingForm.series} onChange={e => setIncomingForm({ ...incomingForm, series: e.target.value })} style={inputStyle} /></label>
          </div>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8 }}>
            <label>Data *<input type="date" required value={incomingForm.issuedAt} onChange={e => setIncomingForm({ ...incomingForm, issuedAt: e.target.value })} style={inputStyle} /></label>
            <label>Fornecedor<input value={incomingForm.supplierName} onChange={e => setIncomingForm({ ...incomingForm, supplierName: e.target.value })} style={inputStyle} /></label>
          </div>
          <h3 style={{ fontSize: 13, marginTop: 4 }}>Materiais da nota</h3>
          {incomingForm.items.map((item, index) => <div key={index} style={{ display: 'grid', gridTemplateColumns: 'minmax(130px,1fr) 90px auto', gap: 7, alignItems: 'end' }}>
            <label>Produto<select required value={item.productId} onChange={e => updateIncomingItem(index, 'productId', e.target.value)} style={inputStyle}><option value="">Selecione</option>{products.map(product => <option key={product.id} value={product.id}>{product.name}</option>)}</select></label>
            <label>Quantidade<input type="number" min="1" required value={item.quantityReceived} onChange={e => updateIncomingItem(index, 'quantityReceived', e.target.value)} style={inputStyle} /></label>
            <button type="button" className="btn-ghost" disabled={incomingForm.items.length === 1} onClick={() => setIncomingForm({ ...incomingForm, items: incomingForm.items.filter((_, i) => i !== index) })}>Remover</button>
          </div>)}
          <button type="button" className="btn-ghost" onClick={() => setIncomingForm({ ...incomingForm, items: [...incomingForm.items, { productId: '', description: '', quantityReceived: 1 }] })}>Adicionar material</button>
          {products.length === 0 && <p style={{ color: 'var(--accent-amber)', fontSize: 12 }}>Cadastre primeiro os materiais em <Link to="/produtos">Produtos</Link>.</p>}
          <button className="btn-primary" disabled={products.length === 0}>Salvar nota de entrada</button>
        </form>
        <div style={{ display: 'grid', gap: 12 }}>
          {incoming.length === 0 ? <div className="glass-card" style={{ padding: 20, color: 'var(--text-secondary)' }}>Nenhuma nota de entrada registrada.</div> : incoming.map(invoice => <article className="glass-card" key={invoice.id} style={{ padding: 16 }}>
            <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12, flexWrap: 'wrap' }}><div><strong>NF {invoice.invoiceNumber}-{invoice.series}</strong><div style={{ color: 'var(--text-secondary)', fontSize: 12 }}>{invoice.issuedAt} · {invoice.supplierName || 'Fornecedor não informado'}</div></div>
              <span style={{ alignSelf: 'center', fontSize: 11, color: invoice.items.every(item => item.remaining === 0) ? 'var(--text-muted)' : invoice.materialRegistered && invoice.booked ? '#34d399' : '#fbbf24' }}>
                {invoice.items.every(item => item.remaining === 0) ? 'Sem saldo para retirada' : invoice.materialRegistered && invoice.booked ? 'Saldo disponível' : 'Aguardando liberação'}
              </span>
              <div style={{ display: 'flex', gap: 6, alignItems: 'center', flexWrap: 'wrap' }}>
                <span style={{ fontSize: 11, color: invoice.materialRegistered ? '#34d399' : '#fbbf24' }}>Registro: {invoice.materialRegistered ? 'Concluído' : 'Pendente'}</span>
                {!invoice.materialRegistered && <button className="btn-ghost" onClick={() => completeStage(invoice, 'material-registration')}>Concluir registro</button>}
                <span style={{ fontSize: 11, color: invoice.booked ? '#34d399' : '#fbbf24' }}>Escrituração: {invoice.booked ? 'Concluída' : 'Pendente'}</span>
                {!invoice.booked && <button className="btn-ghost" onClick={() => completeStage(invoice, 'bookkeeping')}>Concluir escrituração</button>}
              </div>
            </div>
            <div style={{ overflowX: 'auto', marginTop: 12 }}><table style={{ width: '100%', textAlign: 'left', fontSize: 12, borderCollapse: 'collapse' }}><thead><tr style={{ color: 'var(--text-muted)' }}><th>Material</th><th>Recebido</th><th>Retirado</th><th>Saldo da nota</th></tr></thead><tbody>{invoice.items.map(item => <tr key={item.id} style={{ borderTop: '1px solid var(--border-hairline)' }}><td>{item.productName}</td><td>{item.received}</td><td>{item.withdrawn}</td><td style={{ color: item.remaining === 0 ? 'var(--text-muted)' : '#34d399' }}>{item.remaining === 0 ? 'Sem saldo' : item.remaining}</td></tr>)}</tbody></table></div>
          </article>)}
        </div>
      </div>}

      {tab === 'outgoing' && <div style={{ display: 'grid', gridTemplateColumns: 'minmax(300px,.8fr) minmax(400px,1.2fr)', gap: 16, alignItems: 'start' }}>
        <form className="glass-card" onSubmit={createOutgoing} style={{ padding: 18, display: 'grid', gap: 12 }}>
          <h2 style={{ fontSize: 16 }}>Registrar nota de saída para manutenção</h2>
          <div style={{ display: 'grid', gridTemplateColumns: '1fr 100px', gap: 8 }}><label>Número *<input required value={outgoingForm.invoiceNumber} onChange={e => setOutgoingForm({ ...outgoingForm, invoiceNumber: e.target.value })} style={inputStyle} /></label><label>Série *<input required value={outgoingForm.series} onChange={e => setOutgoingForm({ ...outgoingForm, series: e.target.value })} style={inputStyle} /></label></div>
          <label>Data *<input type="date" required value={outgoingForm.issuedAt} onChange={e => setOutgoingForm({ ...outgoingForm, issuedAt: e.target.value })} style={inputStyle} /></label>
          {outgoingForm.items.map((item, index) => {
            const selected = availableSourceItems.find(source => source.itemId === Number(item.sourceItemId));
            return <div key={index} style={{ display: 'grid', gridTemplateColumns: 'minmax(150px,1fr) 85px auto', gap: 7, alignItems: 'end' }}>
              <label>Origem e material<select required value={item.sourceItemId} onChange={e => updateOutgoingItem(index, 'sourceItemId', e.target.value)} style={inputStyle}><option value="">Escolha NF e produto</option>{availableSourceItems.map(source => <option key={source.itemId} value={source.itemId}>NF {source.invoiceNumber}-{source.series} · {source.productName} (saldo {source.quantityAvailable})</option>)}</select></label>
              <label>Quantidade<input type="number" min="1" max={selected?.quantityAvailable || undefined} required value={item.quantity} onChange={e => updateOutgoingItem(index, 'quantity', e.target.value)} style={inputStyle} /></label>
              <button type="button" className="btn-ghost" disabled={outgoingForm.items.length === 1} onClick={() => setOutgoingForm({ ...outgoingForm, items: outgoingForm.items.filter((_, i) => i !== index) })}>Remover</button>
            </div>;
          })}
          <button type="button" className="btn-ghost" onClick={() => setOutgoingForm({ ...outgoingForm, items: [...outgoingForm.items, { sourceItemId: '', quantity: 1 }] })}>Adicionar material / outra nota de origem</button>
          <label>Observações<textarea rows="2" value={outgoingForm.notes} onChange={e => setOutgoingForm({ ...outgoingForm, notes: e.target.value })} style={inputStyle} /></label>
          <p style={{ color: 'var(--text-secondary)', fontSize: 12 }}>Cada linha consome o saldo da nota de entrada selecionada. As saídas serão contabilizadas como “Em manutenção”.</p>
          <button className="btn-primary" disabled={availableSourceItems.length === 0}>Registrar nota de saída</button>
          {availableSourceItems.length === 0 && <p style={{ color: 'var(--accent-amber)', fontSize: 12 }}>Não há saldo liberado. Conclua Registro e Escrituração das notas de entrada.</p>}
        </form>
        <div style={{ display: 'grid', gap: 12 }}>
          {outgoing.length === 0 ? <div className="glass-card" style={{ padding: 20, color: 'var(--text-secondary)' }}>Nenhuma nota de saída registrada.</div> : outgoing.map(invoice => <article key={invoice.id} className="glass-card" style={{ padding: 16 }}>
            <strong>NF de saída {invoice.invoiceNumber}-{invoice.series}</strong><div style={{ color: 'var(--text-secondary)', fontSize: 12 }}>{invoice.issuedAt}</div>
            <div style={{ overflowX: 'auto', marginTop: 10 }}><table style={{ width: '100%', minWidth: 620, textAlign: 'left', fontSize: 12, borderCollapse: 'collapse' }}><thead><tr style={{ color: 'var(--text-muted)' }}><th>Material</th><th>NF de entrada</th><th>Enviado</th><th>Em manutenção</th><th>Reparado</th><th>Substituído</th><th>Sem retorno</th></tr></thead><tbody>{invoice.items.map(item => <tr key={item.id} style={{ borderTop: '1px solid var(--border-hairline)' }}><td>{item.productName}</td><td>{item.sourceInvoiceNumber}-{item.sourceSeries}</td><td>{item.quantity}</td><td style={{ color: item.inMaintenance ? 'var(--accent-amber)' : 'var(--text-secondary)' }}>{item.inMaintenance}</td><td>{item.returnedRepaired}</td><td>{item.replaced}</td><td>{item.notReturning}</td></tr>)}</tbody></table></div>
          </article>)}
        </div>
      </div>}

      {tab === 'maintenance' && <div style={{ display: 'grid', gridTemplateColumns: 'minmax(300px,.8fr) minmax(400px,1.2fr)', gap: 16, alignItems: 'start' }}>
        <form className="glass-card" onSubmit={recordResolution} style={{ padding: 18, display: 'grid', gap: 12 }}>
          <h2 style={{ fontSize: 16 }}>Registrar retorno ou encerramento</h2>
          <label>Item em manutenção<select required value={resolutionForm.outgoingItemId} onChange={e => setResolutionForm({ ...resolutionForm, outgoingItemId: e.target.value })} style={inputStyle}><option value="">Selecione</option>{pendingMaintenanceItems.map(item => <option key={item.id} value={item.id}>NF {item.outgoingNumber}-{item.outgoingSeries} · {item.productName} (pendente {item.inMaintenance})</option>)}</select></label>
          <label>Desfecho<select value={resolutionForm.outcome} onChange={e => setResolutionForm({ ...resolutionForm, outcome: e.target.value })} style={inputStyle}><option value="RETURNED_REPAIRED">Retornou reparado</option><option value="REPLACED">Foi substituído</option><option value="NOT_RETURNING">Não retornará</option></select></label>
          <label>Quantidade<input type="number" min="1" max={pendingMaintenanceItems.find(item => item.id === Number(resolutionForm.outgoingItemId))?.inMaintenance || undefined} required value={resolutionForm.quantity} onChange={e => setResolutionForm({ ...resolutionForm, quantity: e.target.value })} style={inputStyle} /></label>
          <label>Observações<textarea rows="3" value={resolutionForm.notes} onChange={e => setResolutionForm({ ...resolutionForm, notes: e.target.value })} style={inputStyle} /></label>
          <button className="btn-primary" disabled={pendingMaintenanceItems.length === 0}>Registrar desfecho</button>
          {pendingMaintenanceItems.length === 0 && <p style={{ color: 'var(--text-secondary)', fontSize: 12 }}>Não há itens aguardando retorno.</p>}
        </form>
        <section className="glass-card" style={{ padding: 16 }}><h2 style={{ fontSize: 16, marginBottom: 12 }}>Acompanhamento da manutenção</h2>
          {pendingMaintenanceItems.length === 0 ? <p style={{ color: 'var(--text-secondary)' }}>Nenhum equipamento pendente.</p> : <div style={{ overflowX: 'auto' }}><table style={{ width: '100%', textAlign: 'left', borderCollapse: 'collapse', fontSize: 12 }}><thead><tr style={{ color: 'var(--text-muted)' }}><th>NF saída</th><th>Produto</th><th>Origem</th><th>Enviado</th><th>Pendente</th></tr></thead><tbody>{pendingMaintenanceItems.map(item => <tr key={item.id} style={{ borderTop: '1px solid var(--border-hairline)' }}><td>{item.outgoingNumber}-{item.outgoingSeries}</td><td>{item.productName}</td><td>{item.sourceInvoiceNumber}-{item.sourceSeries}</td><td>{item.quantity}</td><td style={{ color: 'var(--accent-amber)' }}>{item.inMaintenance}</td></tr>)}</tbody></table></div>}
        </section>
      </div>}

      {tab === 'balances' && <section className="glass-card" style={{ overflowX: 'auto' }}><table style={{ width: '100%', minWidth: 620, borderCollapse: 'collapse', textAlign: 'left' }}><thead><tr style={{ color: 'var(--text-muted)', fontSize: 11, textTransform: 'uppercase' }}>{['Produto', 'Aguardando liberação', 'Disponível', 'Em manutenção', 'Total controlado'].map(label => <th key={label} style={{ padding: 14 }}>{label}</th>)}</tr></thead><tbody>{balances.length === 0 ? <tr><td colSpan="5" style={{ padding: 24, color: 'var(--text-secondary)' }}>Ainda não há materiais registrados por nota.</td></tr> : balances.map(item => <tr key={item.productId} style={{ borderTop: '1px solid var(--border-hairline)' }}><td style={{ padding: 14 }}>{item.productName}</td><td style={{ padding: 14 }}>{item.awaitingRelease}</td><td style={{ padding: 14, color: '#34d399' }}>{item.available}</td><td style={{ padding: 14, color: 'var(--accent-amber)' }}>{item.inMaintenance}</td><td style={{ padding: 14 }}>{item.totalControlled}</td></tr>)}</tbody></table></section>}
    </>}
  </div>;
}
