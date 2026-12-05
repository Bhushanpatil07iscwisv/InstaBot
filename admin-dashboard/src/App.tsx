import { useState } from 'react';
const API = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '');
export default function App() {
 const [token,setToken]=useState(''), [email,setEmail]=useState(''), [password,setPassword]=useState('');
 const [data,setData]=useState<unknown>(null), [error,setError]=useState(''), [busy,setBusy]=useState(false);
 async function load(section: string, auth = token) {
  setBusy(true); setError(''); setData(null);
  try { const res=await fetch(API+'/api/admin/'+section,{headers:{Authorization:'Bearer '+auth}}); const body=await res.json(); if(!res.ok) throw new Error(body.error || 'Request failed'); setData(body); }
  catch(e){setError(e instanceof Error ? e.message : 'Network error');} finally{setBusy(false);}
 }
 async function login(e: React.FormEvent) {
  e.preventDefault();setBusy(true);setError('');
  try {const res=await fetch(API+'/api/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({email,password})});const body=await res.json();if(!res.ok) throw new Error(body.error);if(body.user.role!=='ADMIN') throw new Error('Administrator account required');setToken(body.token);setPassword('');await load('metrics',body.token);}
  catch(e){setError(e instanceof Error ? e.message : 'Cannot connect to backend');}finally{setBusy(false);}
 }
 return <main style={{maxWidth:1000,margin:'40px auto',padding:24,fontFamily:'system-ui'}}><h1>Insta Bot · Admin</h1><p>Development sandbox. Billing estimates are not collected revenue; rewards are based on submitted telemetry.</p>
 {!token ? <form onSubmit={login}><label>Email <input type="email" required value={email} onChange={e=>setEmail(e.target.value)}/></label><label>Password <input type="password" required value={password} onChange={e=>setPassword(e.target.value)}/></label><button disabled={busy}>Sign in</button></form> : <nav>{['metrics','billing','ledger','payouts','sponsors'].map(x=><button key={x} disabled={busy} onClick={()=>load(x)}>{x}</button>)}<button onClick={()=>{setToken('');setData(null);}}>Sign out</button></nav>}
 {error && <p role="alert">{error}</p>}{busy && <p role="status">Loading…</p>}{data!==null && <pre style={{whiteSpace:'pre-wrap',overflowWrap:'anywhere'}}>{JSON.stringify(data,null,2)}</pre>}</main>;
}
