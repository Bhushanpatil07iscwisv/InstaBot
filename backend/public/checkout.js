const ticket = location.hash.slice(1); // Fragment is never sent in the URL to server logs.
const statusNode = document.getElementById('status'), pay = document.getElementById('pay');
let checkout;
async function api(path, body) {
 const res = await fetch('/api/billing/' + path, {method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
 const data = await res.json(); if(!res.ok) throw Error(data.error || 'Request failed'); return data;
}
(async () => {
 try {
  checkout = await api('session', {ticket});
  document.getElementById('price').textContent = '₹' + (checkout.amount/100).toFixed(2) + ' for one month. Later months cost ₹50.';
  pay.disabled = checkout.paid;
  if(checkout.paid) statusNode.textContent='Already paid. Return to the app and refresh.';
 } catch(e) { statusNode.textContent=e.message; }
})();
pay.onclick = () => {
 if(!checkout || typeof Razorpay === 'undefined') {statusNode.textContent='Checkout could not load. Check your connection and refresh.';return;}
 pay.disabled=true;
 const rzp = new Razorpay({key:checkout.key,order_id:checkout.orderId,amount:checkout.amount,currency:'INR',name:'Insta Bot',description:'TEST monthly membership · manual renewal',
 handler:async response => {
  try {
   await api('verify',{ticket,paymentId:response.razorpay_payment_id,signature:response.razorpay_signature});
   statusNode.textContent='Test payment verified. Return to Insta Bot and refresh membership.';
  } catch(e) {statusNode.textContent=e.message + ' If payment was captured, the webhook will update your membership. Do not pay again yet.';}
 },modal:{ondismiss:()=>{pay.disabled=false;statusNode.textContent='Checkout closed. Membership is activated only after a captured payment is verified.';}}});
 rzp.on('payment.failed',()=>{pay.disabled=false;statusNode.textContent='Test payment failed. You can retry.';});
 rzp.open();
};
