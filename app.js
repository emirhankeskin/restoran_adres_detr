const STORAGE_KEY = 'musteri-defteri-v1';
const $ = (selector) => document.querySelector(selector);
const list = $('#customerList');
const dialog = $('#customerDialog');
const form = $('#customerForm');
let customers = readCustomers();
let toastTimer;

function readCustomers() {
  try {
    const value = JSON.parse(localStorage.getItem(STORAGE_KEY) || '[]');
    return Array.isArray(value) ? value.filter((item) => item && item.id && item.name && item.phone && item.address) : [];
  } catch { return []; }
}
function saveCustomers() { localStorage.setItem(STORAGE_KEY, JSON.stringify(customers)); }
function normalizePhone(value) { return String(value || '').replace(/\D/g, ''); }
function escapeHtml(value) { return String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":'&#39;' }[char])); }
function initials(name) { return name.trim().split(/\s+/).slice(0,2).map((part) => part[0] || '').join('').toLocaleUpperCase('tr-TR'); }
function mapsUrl(customer) {
  const query = customer.latitude !== '' && customer.longitude !== ''
    ? `${customer.latitude},${customer.longitude}` : customer.address;
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(query)}`;
}
function render() {
  const query = $('#search').value.trim().toLocaleLowerCase('tr-TR');
  const digits = normalizePhone(query);
  const matches = customers.filter((customer) => {
    const text = `${customer.name} ${customer.phone} ${customer.address}`.toLocaleLowerCase('tr-TR');
    return !query || text.includes(query) || (digits && normalizePhone(customer.phone).includes(digits));
  }).sort((a,b) => a.name.localeCompare(b.name, 'tr'));
  $('#resultCount').textContent = `${matches.length} müşteri`;
  $('#emptyState').classList.toggle('show', customers.length === 0);
  list.innerHTML = matches.map((customer) => `
    <article class="customer-card">
      <div class="card-main"><div class="card-title"><div class="avatar">${escapeHtml(initials(customer.name))}</div><h3>${escapeHtml(customer.name)}</h3></div>
        <div class="card-lines"><span class="phone-line">${escapeHtml(customer.phone)}</span><span>${escapeHtml(customer.address)}</span></div>
      </div>
      <div class="card-actions"><a class="icon-button" href="tel:${encodeURIComponent(customer.phone)}">☎ Ara</a><a class="icon-button map-action" href="${mapsUrl(customer)}" target="_blank" rel="noopener">⌖ Harita</a><button class="icon-button edit-action" data-edit="${escapeHtml(customer.id)}">Düzenle</button></div>
    </article>`).join('');
  if (customers.length && matches.length === 0) list.innerHTML = '<div class="empty-state show"><h3>Sonuç bulunamadı</h3><p>Başka bir isim, telefon veya adres deneyin.</p></div>';
}
function showToast(message) {
  const toast = $('#toast'); toast.textContent = message; toast.classList.add('show');
  clearTimeout(toastTimer); toastTimer = setTimeout(() => toast.classList.remove('show'), 2400);
}
function openForm(customer = null) {
  form.reset(); $('#formError').textContent = '';
  $('#customerId').value = customer?.id || '';
  $('#name').value = customer?.name || ''; $('#phone').value = customer?.phone || ''; $('#address').value = customer?.address || '';
  $('#latitude').value = customer?.latitude || ''; $('#longitude').value = customer?.longitude || '';
  $('#dialogTitle').textContent = customer ? 'Müşteriyi düzenle' : 'Yeni müşteri';
  $('#locationHint').textContent = customer?.latitude && customer?.longitude ? `${customer.latitude}, ${customer.longitude}` : 'Adres Harita düğmesinde aranır. Koordinat eklerseniz nokta doğrudan açılır.';
  dialog.showModal();
}

$('#addCustomer').addEventListener('click', () => openForm());
$('#emptyAdd').addEventListener('click', () => openForm());
$('#closeDialog').addEventListener('click', () => dialog.close());
$('#cancelDialog').addEventListener('click', () => dialog.close());
$('#search').addEventListener('input', render);
list.addEventListener('click', (event) => {
  const button = event.target.closest('[data-edit]'); if (!button) return;
  const customer = customers.find((item) => item.id === button.dataset.edit); if (customer) openForm(customer);
});
$('#getLocation').addEventListener('click', () => {
  if (!navigator.geolocation) { showToast('Bu cihaz konum bilgisini desteklemiyor.'); return; }
  $('#locationHint').textContent = 'Bu telefonun mevcut konumu için izin bekleniyor…';
  navigator.geolocation.getCurrentPosition((position) => {
    $('#latitude').value = position.coords.latitude.toFixed(6);
    $('#longitude').value = position.coords.longitude.toFixed(6);
    $('#locationHint').textContent = 'Bu telefonun konumu eklendi. Müşteri konumunu eklemek için telefonu o adresteyken kullanın.';
  }, () => {
    $('#locationHint').textContent = 'Konum alınamadı. Tarayıcı iznini kontrol edin veya koordinatları girin.';
  }, { enableHighAccuracy: true, timeout: 12000, maximumAge: 60000 });
});
form.addEventListener('submit', (event) => {
  event.preventDefault();
  const latitude = $('#latitude').value.trim().replace(',', '.');
  const longitude = $('#longitude').value.trim().replace(',', '.');
  if ((latitude && !longitude) || (!latitude && longitude)) { $('#formError').textContent = 'Harita konumu için enlem ve boylamı birlikte girin.'; return; }
  if (latitude && (!Number.isFinite(Number(latitude)) || Math.abs(Number(latitude)) > 90 || !Number.isFinite(Number(longitude)) || Math.abs(Number(longitude)) > 180)) { $('#formError').textContent = 'Enlem veya boylam geçerli görünmüyor.'; return; }
  const id = $('#customerId').value || (crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random()}`);
  const customer = { id, name: $('#name').value.trim(), phone: $('#phone').value.trim(), address: $('#address').value.trim(), latitude, longitude };
  const index = customers.findIndex((item) => item.id === id);
  if (index >= 0) customers[index] = customer; else customers.push(customer);
  saveCustomers(); render(); dialog.close(); showToast(index >= 0 ? 'Müşteri bilgileri güncellendi.' : 'Müşteri kaydedildi.');
});
$('#exportData').addEventListener('click', () => {
  const blob = new Blob([JSON.stringify(customers, null, 2)], { type: 'application/json' });
  const url = URL.createObjectURL(blob); const link = document.createElement('a'); link.href = url; link.download = `musteri-defteri-${new Date().toISOString().slice(0,10)}.json`; link.click(); URL.revokeObjectURL(url);
});
$('#importData').addEventListener('change', async (event) => {
  const file = event.target.files?.[0]; if (!file) return;
  try {
    const parsed = JSON.parse(await file.text());
    if (!Array.isArray(parsed) || !parsed.every((item) => item?.name && item?.phone && item?.address)) throw new Error('invalid');
    const incoming = parsed.map((item) => ({ id: String(item.id || (crypto.randomUUID ? crypto.randomUUID() : Date.now() + Math.random())), name: String(item.name), phone: String(item.phone), address: String(item.address), latitude: String(item.latitude || ''), longitude: String(item.longitude || '') }));
    const byId = new Map(customers.map((item) => [item.id, item])); incoming.forEach((item) => byId.set(item.id, item)); customers = [...byId.values()]; saveCustomers(); render(); showToast(`${incoming.length} kayıt yüklendi.`);
  } catch { showToast('Yedek dosyası okunamadı.'); }
  event.target.value = '';
});
render();
if ('serviceWorker' in navigator && location.protocol.startsWith('http')) navigator.serviceWorker.register('./sw.js').catch(() => {});
