let token=sessionStorage.getItem('rh-token');
export function setToken(value){token=value;if(value)sessionStorage.setItem('rh-token',value);else sessionStorage.removeItem('rh-token');}
export async function api(path,options={}) {
  const response=await fetch('/api'+path,{...options,headers:{'Content-Type':'application/json',...(token?{Authorization:`Bearer ${token}`} : {}),...options.headers},body:options.body===undefined?undefined:JSON.stringify(options.body)});
  if(!response.ok){let data;try{data=await response.json();}catch{data={};}if(response.status===401&&token){setToken(null);window.dispatchEvent(new Event('rh-expired'));}throw new Error(data.message||({401:'Please sign in again.',403:'You do not have access to this action.'}[response.status])||'Something went wrong. Please try again.');}
  if(response.status===204)return null;
  if(options.raw)return response.blob();
  return response.json();
}
export const label=value=>value?value.toLowerCase().replaceAll('_',' ').replace(/\b\w/g,c=>c.toUpperCase()):'Unassigned';
export const date=value=>value?new Date(value).toLocaleDateString(undefined,{month:'short',day:'numeric'}):'—';
export const initials=name=>name?.split(' ').map(p=>p[0]).slice(0,2).join('')||'?';
export const active=t=>!['RESOLVED','CLOSED'].includes(t.status);
