const form = document.querySelector("#search-form");
const input = document.querySelector("#search-input");
const button = document.querySelector("#search-button");
const grid = document.querySelector("#results-grid");
const title = document.querySelector("#results-title");
const summary = document.querySelector("#results-summary");
const statusPill = document.querySelector("#status-pill");
const setupPanel = document.querySelector("#setup-panel");
const suggestions = document.querySelectorAll("[data-query]");
const orderForm = document.querySelector("#order-form");
const cartItems = document.querySelector("#cart-items");
const cartTotal = document.querySelector("#cart-total");
const cartMessage = document.querySelector("#cart-message");
const placeOrderButton = document.querySelector("#place-order");
const orderResult = document.querySelector("#order-result");

const previewProducts = [
  { sku: "DOG-TOY-001", name: "Heavy Duty Rope", description: "A durable cotton rope for tugging, fetching, and energetic play.", price: 12, stockAmount: 31, petType: "DOG", productType: "TOY" },
  { sku: "CAT-HOME-001", name: "Indoor Window Perch", description: "A padded suction-mounted window bed for indoor cats.", price: 32, stockAmount: 9, petType: "CAT", productType: "HABITAT" },
  { sku: "FISH-HOME-002", name: "Quiet Bubble Filter", description: "A low-noise filter for small and medium fish tanks.", price: 22, stockAmount: 17, petType: "FISH", productType: "HABITAT" },
  { sku: "DOG-HEALTH-002", name: "Dental Sticks", description: "Daily dental chews sized for small dogs and puppies.", price: 13, stockAmount: 28, petType: "DOG", productType: "HEALTH" },
  { sku: "RABBIT-HOME-001", name: "Woven Grass Hideaway", description: "An edible woven shelter for resting rabbits.", price: 25, stockAmount: 11, petType: "RABBIT", productType: "HABITAT" },
  { sku: "HAMSTER-TOY-001", name: "Silent Exercise Wheel", description: "A stable quiet wheel for nighttime hamster exercise.", price: 19, stockAmount: 15, petType: "HAMSTER", productType: "TOY" }
];

const currency = new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" });
let searchReady = false;
let orderReady = false;
let pendingIdempotencyKey;
const cart = new Map();

form.addEventListener("submit", event => {
  event.preventDefault();
  const query = input.value.trim();
  if (query) search(query);
});

suggestions.forEach(suggestion => suggestion.addEventListener("click", () => {
  input.value = suggestion.dataset.query;
  search(suggestion.dataset.query);
}));

orderForm.addEventListener("submit", placeOrder);

boot();

async function boot() {
  loadingCards();
  try {
    const response = await fetch("/api/status");
    if (!response.ok) throw new Error(`Status ${response.status}`);
    const status = await response.json();
    searchReady = status.searchReady;
    orderReady = status.databaseEnabled;
    statusPill.textContent = searchReady ? "Semantic search ready" : "Preview mode";
    statusPill.classList.toggle("ready", searchReady);
    setupPanel.hidden = searchReady;
    if (status.databaseEnabled) {
      await loadCatalog();
    } else {
      renderProducts(previewProducts, "Preview catalog");
      summary.textContent = "Sample products · connect Oracle for live search";
      cartMessage.textContent = "Connect Oracle to quote and place transactional orders.";
    }
  } catch (error) {
    console.error(error);
    statusPill.textContent = "Service unavailable";
    setupPanel.hidden = false;
    showEmpty("The application status endpoint is unavailable.");
  }
}

async function loadCatalog() {
  loadingCards();
  title.textContent = "Pet-store catalog";
  const response = await fetch("/api/products");
  if (!response.ok) throw new Error(`Catalog ${response.status}`);
  renderProducts(await response.json(), "All products");
}

async function search(query) {
  if (!searchReady) {
    setupPanel.hidden = false;
    setupPanel.scrollIntoView({ behavior: "smooth", block: "center" });
    return;
  }
  button.disabled = true;
  button.querySelector("span").textContent = "Searching";
  title.textContent = `Results for “${query}”`;
  summary.textContent = "Comparing vector meaning…";
  loadingCards();
  try {
    const position = await currentPosition();
    const params = new URLSearchParams({ q: query });
    if (position) {
      params.set("latitude", position.latitude);
      params.set("longitude", position.longitude);
    }
    const response = await fetch(`/api/search?${params}`);
    if (!response.ok) {
      const body = await response.json().catch(() => ({}));
      throw new Error(body.message || `Search ${response.status}`);
    }
    renderProducts((await response.json()).map(result => ({ ...result.product, closestStore: result.closestStore })), `Semantic results for “${query}”`);
    document.querySelector("#catalog").scrollIntoView({ behavior: "smooth" });
  } catch (error) {
    console.error(error);
    showEmpty(error.message || "Search is temporarily unavailable.");
    summary.textContent = "Search unavailable";
  } finally {
    button.disabled = false;
    button.querySelector("span").textContent = "Search";
  }
}

function currentPosition() {
  if (!navigator.geolocation) return Promise.resolve(null);
  return new Promise(resolve => navigator.geolocation.getCurrentPosition(
    location => resolve(location.coords),
    () => resolve(null),
    { timeout: 2500, maximumAge: 300000 }
  ));
}

function renderProducts(products, label) {
  title.textContent = label;
  summary.textContent = `${products.length} product${products.length === 1 ? "" : "s"}`;
  grid.setAttribute("aria-busy", "false");
  if (!products.length) {
    showEmpty("No close matches yet. Try describing the pet or need differently.");
    return;
  }
  grid.replaceChildren(...products.map(productCard));
}

function productCard(product) {
  const article = document.createElement("article");
  article.className = "product-card";

  const meta = element("div", "product-meta");
  meta.append(element("span", "badge", `${label(product.petType)} · ${label(product.productType)}`));
  meta.append(element("span", "stock", product.stockAmount > 0 ? `${product.stockAmount} in stock` : "Out of stock"));

  const heading = element("h3", "", product.name);
  const description = element("p", "", product.description);
  const store = product.closestStore
    ? element("p", "store-recommendation", `Closest stocked store: ${product.closestStore.name} · ${product.closestStore.distanceKm.toFixed(1)} km`)
    : null;
  const footer = element("div", "product-footer");
  footer.append(element("strong", "price", currency.format(product.price)));
  footer.append(element("span", "sku", product.sku));
  const addButton = element("button", "add-to-order", product.stockAmount > 0 ? "Add to order" : "Out of stock");
  addButton.type = "button";
  addButton.disabled = !orderReady || product.stockAmount < 1;
  addButton.addEventListener("click", () => addToCart(product));
  article.append(meta, heading, description);
  if (store) article.append(store);
  article.append(footer, addButton);
  return article;
}

function addToCart(product) {
  const existing = cart.get(product.sku);
  const quantity = Math.min((existing?.quantity || 0) + 1, Math.min(product.stockAmount, 25));
  cart.set(product.sku, { product, quantity });
  pendingIdempotencyKey = undefined;
  renderCart();
  quoteCart();
}

function changeQuantity(sku, delta) {
  const item = cart.get(sku);
  if (!item) return;
  const quantity = item.quantity + delta;
  if (quantity < 1) cart.delete(sku);
  else item.quantity = Math.min(quantity, Math.min(item.product.stockAmount, 25));
  pendingIdempotencyKey = undefined;
  renderCart();
  if (cart.size) quoteCart();
}

function renderCart() {
  if (!cart.size) {
    cartItems.replaceChildren(element("p", "cart-empty", "Your cart is empty."));
    cartTotal.textContent = currency.format(0);
    cartMessage.textContent = orderReady ? "Add products from the catalog to begin." : "Connect Oracle to place orders.";
    placeOrderButton.disabled = true;
    return;
  }
  cartItems.replaceChildren(...Array.from(cart.values(), cartLine));
  placeOrderButton.disabled = !orderReady;
}

function cartLine(item) {
  const row = element("div", "cart-line");
  const copy = element("div", "cart-line-copy");
  copy.append(element("strong", "", item.product.name), element("small", "", item.product.sku));
  const controls = element("div", "quantity-controls");
  const minus = element("button", "", "−");
  minus.type = "button";
  minus.setAttribute("aria-label", `Remove one ${item.product.name}`);
  minus.addEventListener("click", () => changeQuantity(item.product.sku, -1));
  const count = element("span", "", String(item.quantity));
  const plus = element("button", "", "+");
  plus.type = "button";
  plus.setAttribute("aria-label", `Add one ${item.product.name}`);
  plus.disabled = item.quantity >= Math.min(item.product.stockAmount, 25);
  plus.addEventListener("click", () => changeQuantity(item.product.sku, 1));
  controls.append(minus, count, plus);
  row.append(copy, controls);
  return row;
}

async function quoteCart() {
  cartMessage.textContent = "Reading current prices and inventory…";
  try {
    const response = await fetch("/api/orders/quote", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ items: orderLines() })
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.message || `Quote ${response.status}`);
    cartTotal.textContent = currency.format(body.subtotal);
    cartMessage.textContent = body.available ? "All items are currently available." : "Adjust quantities: some stock is unavailable.";
    placeOrderButton.disabled = !body.available;
  } catch (error) {
    cartMessage.textContent = error.message || "Quote unavailable.";
    placeOrderButton.disabled = true;
  }
}

async function placeOrder(event) {
  event.preventDefault();
  if (!cart.size || !orderReady) return;
  const data = new FormData(orderForm);
  pendingIdempotencyKey ||= crypto.randomUUID();
  const numberOrNull = name => data.get(name) ? Number(data.get(name)) : null;
  const request = {
    idempotencyKey: pendingIdempotencyKey,
    customer: { name: data.get("name"), email: data.get("email") },
    delivery: {
      address: data.get("address"),
      latitude: numberOrNull("latitude"),
      longitude: numberOrNull("longitude")
    },
    items: orderLines(),
    confirmed: data.get("confirmed") === "on"
  };
  placeOrderButton.disabled = true;
  placeOrderButton.firstChild.textContent = "Committing order ";
  orderResult.hidden = true;
  try {
    const response = await fetch("/api/orders", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(request)
    });
    const body = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(body.message || `Order ${response.status}`);
    orderResult.textContent = `${body.orderNumber} confirmed · ${currency.format(body.subtotal)} · inventory committed atomically.`;
    orderResult.hidden = false;
    cart.clear();
    pendingIdempotencyKey = undefined;
    orderForm.reset();
    renderCart();
    await loadCatalog();
  } catch (error) {
    orderResult.textContent = error.message || "The transaction could not be committed.";
    orderResult.hidden = false;
    placeOrderButton.disabled = false;
  } finally {
    placeOrderButton.firstChild.textContent = "Place atomic order ";
  }
}

function orderLines() {
  return Array.from(cart.values(), item => ({ sku: item.product.sku, quantity: item.quantity }));
}

function loadingCards() {
  grid.setAttribute("aria-busy", "true");
  grid.replaceChildren(...Array.from({ length: 6 }, () => element("div", "product-card skeleton")));
}

function showEmpty(message) {
  grid.setAttribute("aria-busy", "false");
  grid.replaceChildren(element("div", "empty-state", message));
}

function element(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
}

function label(value) {
  return value ? value.charAt(0) + value.slice(1).toLowerCase() : "General";
}

renderCart();
