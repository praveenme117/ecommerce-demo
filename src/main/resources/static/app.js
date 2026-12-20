const h = React.createElement;
const { useState, useEffect } = React;
const money = cents => new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(cents / 100);
const link = (path, label, className) => h('a', { href: '#/' + path, className }, label);
async function readJSON(url) {
  const response = await fetch(url);
  if (!response.ok) throw new Error(response.status === 401 ? 'Please sign in to continue.' : 'Could not load this page. Please try again.');
  return response.json();
}
async function postJSON(url, body) {
  const tokenResponse = await fetch('/api/auth/csrf');
  if (!tokenResponse.ok) throw new Error('Could not start a session. Please try again.');
  const csrf = await tokenResponse.json();
  const headers = { [csrf.headerName]: csrf.token };
  if (body) headers['Content-Type'] = 'application/json';
  const response = await fetch(url, { method: 'POST', headers, body: body ? JSON.stringify(body) : undefined });
  if (!response.ok) {
    const data = await response.json().catch(() => ({}));
    throw new Error(data.message || data.detail || (response.status === 401 ? 'Please sign in to continue.' : 'Request failed. Please try again.'));
  }
  return response.status === 204 ? null : response.json();
}
function Art({ product, large }) {
  return h('div', { className: 'art ' + product.artwork + (large ? ' art-large' : ''), 'aria-hidden': true },
    h('span', { className: 'art-orbit' }), h('span', { className: 'object' }), h('span', { className: 'art-caption' }, 'SHOP / DEMO'));
}
function App() {
  const [route, setRoute] = useState(location.hash.slice(2) || 'shop');
  const [products, setProducts] = useState([]);
  const [catalogError, setCatalogError] = useState('');
  const [catalogLoading, setCatalogLoading] = useState(true);
  const [account, setAccount] = useState(null);
  const [checking, setChecking] = useState(true);
  const [cart, setCart] = useState({});
  const [query, setQuery] = useState('');
  const [orders, setOrders] = useState(null);
  const [orderError, setOrderError] = useState('');
  const [orderNotice, setOrderNotice] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [authMessage, setAuthMessage] = useState('');
  const [busy, setBusy] = useState(false);
  const [cartMessage, setCartMessage] = useState('');
  useEffect(() => {
    const update = () => setRoute(location.hash.slice(2) || 'shop');
    window.addEventListener('hashchange', update);
    return () => window.removeEventListener('hashchange', update);
  }, []);
  useEffect(() => {
    readJSON('/api/shop/products').then(setProducts).catch(error => setCatalogError(error.message)).finally(() => setCatalogLoading(false));
    fetch('/api/auth/me').then(response => response.ok ? response.json() : null).then(setAccount).catch(() => setAccount(null)).finally(() => setChecking(false));
  }, []);
  useEffect(() => {
    if (route !== 'orders' || !account) return;
    let live = true;
    setOrders(null); setOrderError('');
    readJSON('/api/shop/orders').then(data => { if (live) setOrders(data); }).catch(error => { if (live) setOrderError(error.message); });
    return () => { live = false; };
  }, [route, account]);
  function go(path) { location.hash = '#/' + path; setRoute(path); window.scrollTo(0, 0); }
  function setQuantity(id, value) {
    setCart(old => { const next = { ...old }; if (value <= 0) delete next[id]; else next[id] = Math.min(20, value); return next; });
    setCartMessage('');
  }
  function add(product) { setQuantity(product.id, (cart[product.id] || 0) + 1); setCartMessage('Added to your bag.'); }
  const lines = products.filter(product => cart[product.id]).map(product => ({ product, quantity: cart[product.id] }));
  const count = Object.values(cart).reduce((sum, value) => sum + value, 0);
  const subtotal = lines.reduce((sum, line) => sum + line.product.priceCents * line.quantity, 0);
  async function submitAuth(event) {
    event.preventDefault(); setBusy(true); setAuthMessage('');
    try {
      const result = await postJSON('/api/auth/' + (route === 'register' ? 'register' : 'login'), { email, password });
      setPassword('');
      if (route === 'register') { setAuthMessage('Account created. Please sign in.'); go('login'); }
      else { setAccount(result); setAuthMessage(''); go(count ? 'cart' : 'shop'); }
    } catch (error) { setAuthMessage(error.message); } finally { setBusy(false); }
  }
  async function signOut() {
    setBusy(true); setAuthMessage('');
    try { await postJSON('/api/auth/logout'); setAccount(null); setCart({}); setEmail(''); setPassword(''); setOrders(null); go('shop'); }
    catch (error) { setAuthMessage(error.message); } finally { setBusy(false); }
  }
  async function placeOrder() {
    if (!account) { setAuthMessage('Sign in to create a demo order.'); go('login'); return; }
    setBusy(true); setCartMessage('');
    try {
      await postJSON('/api/shop/orders', { items: lines.map(line => ({ productId: line.product.id, quantity: line.quantity })) });
      setCart({}); setOrderNotice('Demo order created. No payment or fulfillment is connected.'); go('orders');
    } catch (error) { setCartMessage(error.message); } finally { setBusy(false); }
  }
  const card = product => h('article', { className: 'product-card', key: product.id },
    h('a', { href: '#/product/' + product.id, className: 'art-link', 'aria-label': 'View ' + product.name }, h(Art, { product })),
    h('div', { className: 'product-meta' }, h('span', { className: 'eyebrow' }, product.category), h('span', { className: 'price' }, money(product.priceCents))),
    link('product/' + product.id, product.name, 'product-name'),
    h('button', { type: 'button', className: 'text-button', onClick: () => add(product), disabled: cart[product.id] >= 20 }, cart[product.id] >= 20 ? 'Maximum in bag' : 'Add to bag +'));
  const gate = title => h('section', { className: 'empty-panel' }, h('p', { className: 'eyebrow' }, 'YOUR ACCOUNT'), h('h1', null, title), h('p', null, checking ? 'Checking your session...' : 'Sign in to view this page.'), !checking && link('login', 'Sign in', 'button dark'));
  let content;
  if (route === 'shop' || route === '') {
    const shown = products.filter(p => (p.name + ' ' + p.category).toLowerCase().includes(query.toLowerCase().trim()));
    content = h(React.Fragment, null,
      h('section', { className: 'hero' },
        h('div', { className: 'hero-copy' }, h('p', { className: 'eyebrow' }, 'THE EVERYDAY COLLECTION  /  01'), h('h1', null, 'A little more ', h('em', null, 'considered.'), h('br'), 'Every day.'), h('p', null, 'A small collection of useful things for the moments that make a day.'), h('button', { type: 'button', className: 'button dark', onClick: () => document.getElementById('collection').scrollIntoView({ behavior: 'smooth' }) }, 'Explore the collection  ↗')),
        h('div', { className: 'hero-art', 'aria-hidden': true }, h('span', { className: 'hero-disc' }), h('span', { className: 'hero-vase' }), h('span', { className: 'hero-art-label' }, 'FORM / FUNCTION / FEELING'))),
      h('section', { id: 'collection', className: 'section collection' },
        h('div', { className: 'section-head' }, h('div', null, h('p', { className: 'eyebrow' }, 'THE COLLECTION'), h('h2', null, 'Made for the everyday.')), h('label', { className: 'search-label' }, h('span', { className: 'sr-only' }, 'Search products'), h('input', { type: 'search', placeholder: 'Search the collection', value: query, onChange: e => setQuery(e.target.value) }))),
        h('p', { className: 'muted' }, 'Demo catalogue · Prices shown in USD'),
        cartMessage && h('p', { className: 'notice', role: 'status' }, cartMessage, ' ', link('cart', 'View bag →')),
        catalogLoading ? h('p', null, 'Loading collection...') : catalogError ? h('p', { className: 'notice', role: 'alert' }, catalogError) : shown.length ? h('div', { className: 'product-grid' }, shown.map(card)) : h('p', { className: 'muted' }, 'No products match your search.')));
  } else if (route.startsWith('product/')) {
    const product = products.find(p => p.id === route.slice(8));
    content = catalogLoading ? h('div', { className: 'section' }, 'Loading product...') : !product ? h('section', { className: 'empty-panel' }, h('h1', null, 'Product not found.'), link('shop', 'Back to collection', 'button dark')) :
      h('section', { className: 'section' }, link('shop', '← Back to collection', 'back-link'), h('div', { className: 'detail-grid' }, h(Art, { product, large: true }), h('div', { className: 'detail-copy' }, h('p', { className: 'eyebrow' }, product.category + '  /  DEMO'), h('h1', null, product.name), h('p', { className: 'detail-price' }, money(product.priceCents)), h('p', { className: 'intro' }, product.description), h('p', { className: 'muted' }, 'A sample item for this development store.'), h('button', { type: 'button', className: 'button dark wide', onClick: () => add(product), disabled: cart[product.id] >= 20 }, cart[product.id] >= 20 ? 'Maximum in bag' : 'Add to bag'), cartMessage && h('p', { className: 'notice', role: 'status' }, cartMessage, ' ', link('cart', 'View bag →')))));
  } else if (route === 'cart') {
    content = h('section', { className: 'section narrow' }, h('p', { className: 'eyebrow' }, 'YOUR SELECTION'), h('h1', null, 'Your bag.'), h('p', { className: 'muted' }, 'Your bag lasts for this browser session.'), !lines.length ? h('div', { className: 'empty-panel' }, h('h2', null, 'Nothing here yet.'), h('p', null, 'Find something for your everyday.'), link('shop', 'Explore products', 'button dark')) :
      h('div', { className: 'cart-layout' }, h('div', { className: 'cart-list' }, lines.map(({ product, quantity }) => h('article', { className: 'cart-row', key: product.id }, h('a', { href: '#/product/' + product.id, className: 'cart-art', 'aria-label': 'View ' + product.name }, h(Art, { product })), h('div', { className: 'cart-item' }, h('p', { className: 'eyebrow' }, product.category), link('product/' + product.id, product.name, 'product-name'), h('p', null, money(product.priceCents)), h('div', { className: 'quantity' }, h('button', { type: 'button', onClick: () => setQuantity(product.id, quantity - 1), 'aria-label': 'Decrease ' + product.name }, '−'), h('span', null, quantity), h('button', { type: 'button', onClick: () => setQuantity(product.id, quantity + 1), disabled: quantity >= 20, 'aria-label': 'Increase ' + product.name }, '+')), h('button', { type: 'button', className: 'text-button', onClick: () => setQuantity(product.id, 0) }, 'Remove')), h('strong', null, money(product.priceCents * quantity))))),
      h('aside', { className: 'summary' }, h('h2', null, 'Summary'), h('div', { className: 'summary-line' }, h('span', null, 'Subtotal'), h('strong', null, money(subtotal))), h('p', { className: 'muted' }, 'Demo only. No payment, shipping or fulfillment is connected.'), h('button', { type: 'button', className: 'button dark wide', disabled: busy, onClick: placeOrder }, busy ? 'Creating...' : account ? 'Create demo order' : 'Sign in to continue'), cartMessage && h('p', { className: 'notice', role: 'status' }, cartMessage))));
  } else if (route === 'orders') {
    content = !account ? gate('Your orders.') : h('section', { className: 'section narrow' }, h('p', { className: 'eyebrow' }, 'YOUR ACCOUNT'), h('h1', null, 'Your orders.'), h('p', { className: 'muted' }, 'Demo orders only; no payment or fulfillment is connected.'), orderNotice && h('p', { className: 'notice', role: 'status' }, orderNotice), orderError ? h('p', { className: 'notice', role: 'alert' }, orderError) : orders === null ? h('p', null, 'Loading orders...') : !orders.length ? h('div', { className: 'empty-panel' }, h('h2', null, 'No orders yet.'), h('p', null, 'Your demo orders will appear here.'), link('shop', 'Explore products', 'button dark')) :
      h('div', { className: 'order-list' }, orders.map(order => h('article', { className: 'order-card', key: order.id }, h('div', { className: 'order-head' }, h('div', null, h('p', { className: 'eyebrow' }, 'DEMO ORDER'), h('strong', null, new Date(order.createdAt + 'Z').toLocaleDateString()), h('p', { className: 'muted small' }, 'Reference ' + order.id)), h('strong', null, money(order.totalCents))), h('ul', null, order.items.map(item => h('li', { key: item.productId }, h('span', null, item.productName + ' × ' + item.quantity), h('span', null, money(item.priceCents * item.quantity)))))))));
  } else if (route === 'profile') {
    content = !account ? gate('Your profile.') : h('section', { className: 'section narrow' }, h('p', { className: 'eyebrow' }, 'YOUR ACCOUNT'), h('h1', null, 'Your profile.'), h('div', { className: 'profile-card' }, h('div', { className: 'avatar', 'aria-hidden': true }, account.email.charAt(0).toUpperCase()), h('div', null, h('p', { className: 'eyebrow' }, 'EMAIL ADDRESS'), h('h2', null, account.email), h('p', { className: 'muted small' }, 'Account ID: ' + account.id)), h('div', { className: 'profile-actions' }, link('orders', 'View orders →', 'text-link'), h('button', { className: 'button outline', type: 'button', disabled: busy, onClick: signOut }, busy ? 'Signing out...' : 'Sign out'))), authMessage && h('p', { className: 'notice', role: 'status' }, authMessage));
  } else if (route === 'login' || route === 'register') {
    const register = route === 'register';
    content = h('section', { className: 'auth-wrap' }, h('div', { className: 'auth-card' }, h('p', { className: 'eyebrow' }, 'YOUR ACCOUNT'), h('h1', null, register ? 'Create an account.' : 'Welcome back.'), h('p', { className: 'intro' }, register ? 'Start with your email and a secure password.' : 'Sign in to your shop account.'), h('form', { onSubmit: submitAuth }, h('label', { htmlFor: 'email' }, 'Email address'), h('input', { id: 'email', type: 'email', autoComplete: 'email', required: true, maxLength: 254, value: email, onChange: e => setEmail(e.target.value), placeholder: 'you@example.com' }), h('label', { htmlFor: 'password' }, 'Password'), h('input', { id: 'password', type: 'password', autoComplete: register ? 'new-password' : 'current-password', required: true, minLength: register ? 12 : undefined, maxLength: 72, value: password, onChange: e => setPassword(e.target.value) }), register && h('p', { className: 'hint' }, 'Use at least 12 characters, up to 72 UTF-8 bytes.'), h('button', { className: 'button dark wide', disabled: busy || checking }, busy ? 'Please wait...' : register ? 'Create account' : 'Sign in')), authMessage && h('p', { className: 'notice', role: 'status' }, authMessage), h('p', { className: 'switch' }, register ? 'Already have an account? ' : 'New here? ', h('a', { href: register ? '#/login' : '#/register', onClick: () => { setPassword(''); setAuthMessage(''); } }, register ? 'Sign in' : 'Create an account'))));
  } else {
    content = h('section', { className: 'empty-panel' }, h('h1', null, 'Page not found.'), link('shop', 'Back to shop', 'button dark'));
  }
  return h(React.Fragment, null,
    h('div', { className: 'announcement' }, 'Demo only: use test data and a unique test password · Demo orders only'),
    h('header', { className: 'site-header' }, link('shop', h(React.Fragment, null, h('span', { className: 'brand-mark' }, 'S'), h('span', null, 'SHOP')), 'brand'), h('nav', { 'aria-label': 'Main navigation' }, link('shop', 'Collection', route === 'shop' ? 'active' : ''), link('orders', 'Orders', route === 'orders' ? 'active' : ''), link(account ? 'profile' : 'login', account ? 'Profile' : 'Sign in', route === 'profile' || route === 'login' ? 'active' : ''), link('cart', 'Bag (' + count + ')', route === 'cart' ? 'active' : ''))),
    h('main', null, content),
    h('footer', { className: 'site-footer' }, h('span', null, 'S / SHOP'), h('span', null, 'A development starter. No real purchases.')));
}
ReactDOM.createRoot(document.getElementById('root')).render(h(App));
