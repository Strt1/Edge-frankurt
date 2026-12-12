const DEFAULT_ENDPOINT = "https://www.cloudflare.com/cdn-cgi/trace";
const HISTORY_LIMIT = 30;
const POLL_INTERVAL = 2000;
const TIMEOUT_MS = 5000;

const elements = {
  clock: document.querySelector("#clock"),
  livePill: document.querySelector("#livePill"),
  liveLabel: document.querySelector("#liveLabel"),
  latencyValue: document.querySelector("#latencyValue"),
  latencyMessage: document.querySelector("#latencyMessage"),
  meterFill: document.querySelector("#meterFill"),
  minValue: document.querySelector("#minValue"),
  maxValue: document.querySelector("#maxValue"),
  jitterValue: document.querySelector("#jitterValue"),
  lossValue: document.querySelector("#lossValue"),
  endpointInput: document.querySelector("#endpointInput"),
  testButton: document.querySelector("#testButton"),
  monitorButton: document.querySelector("#monitorButton"),
  chart: document.querySelector("#latencyChart"),
};

const samples = [];
let monitoring = false;
let requestInProgress = false;
let timerId;

elements.endpointInput.value = DEFAULT_ENDPOINT;

function updateClock() {
  elements.clock.textContent = `${new Intl.DateTimeFormat("en-GB", {
    timeZone: "UTC",
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    hour12: false,
  }).format(new Date())} UTC`;
}

function setStatus(state, label) {
  elements.livePill.dataset.state = state;
  elements.liveLabel.textContent = label;
}

function getEndpoint() {
  let url;
  try {
    url = new URL(elements.endpointInput.value.trim());
  } catch {
    throw new Error("Masukkan URL endpoint yang valid.");
  }
  if (url.protocol !== "https:") {
    throw new Error("Endpoint harus menggunakan HTTPS.");
  }
  return url;
}

function recordSample(value) {
  samples.push({ value, time: Date.now() });
  if (samples.length > HISTORY_LIMIT) samples.shift();
  renderStats();
  drawChart();
}

function renderStats() {
  const successful = samples.filter((sample) => sample.value !== null).map((sample) => sample.value);
  const failed = samples.length - successful.length;
  const format = (number) => Number.isInteger(number) ? String(number) : number.toFixed(1);

  elements.minValue.innerHTML = successful.length ? `${format(Math.min(...successful))}<small> ms</small>` : `--<small> ms</small>`;
  elements.maxValue.innerHTML = successful.length ? `${format(Math.max(...successful))}<small> ms</small>` : `--<small> ms</small>`;

  const differences = successful.slice(1).map((value, index) => Math.abs(value - successful[index]));
  const jitter = differences.length ? differences.reduce((sum, value) => sum + value, 0) / differences.length : null;
  elements.jitterValue.innerHTML = jitter === null ? `--<small> ms</small>` : `${format(jitter)}<small> ms</small>`;
  elements.lossValue.innerHTML = `${samples.length ? Math.round((failed / samples.length) * 100) : 0}<small>%</small>`;
}

function drawChart() {
  const canvas = elements.chart;
  const rect = canvas.getBoundingClientRect();
  if (!rect.width || !rect.height) return;
  const ratio = window.devicePixelRatio || 1;
  canvas.width = Math.round(rect.width * ratio);
  canvas.height = Math.round(rect.height * ratio);
  const context = canvas.getContext("2d");
  context.scale(ratio, ratio);
  const width = rect.width;
  const height = rect.height;
  const maxValue = Math.max(100, ...samples.filter((sample) => sample.value !== null).map((sample) => sample.value));
  const y = (value) => height - (Math.min(value, maxValue) / maxValue) * (height - 8) - 4;

  context.lineWidth = 1;
  context.strokeStyle = "#26313a";
  for (const fraction of [0, 0.5, 1]) {
    const gridY = Math.round(4 + fraction * (height - 8)) + 0.5;
    context.beginPath();
    context.moveTo(0, gridY);
    context.lineTo(width, gridY);
    context.stroke();
  }

  context.setLineDash([4, 5]);
  context.strokeStyle = "#73877f";
  context.beginPath();
  context.moveTo(0, y(8));
  context.lineTo(width, y(8));
  context.stroke();
  context.setLineDash([]);

  const points = samples.map((sample, index) => ({
    x: samples.length < 2 ? width : (index / (HISTORY_LIMIT - 1)) * width,
    y: sample.value === null ? null : y(sample.value),
  })).filter((point) => point.y !== null);
  if (points.length < 1) return;

  if (points.length > 1) {
    context.beginPath();
    points.forEach((point, index) => {
      if (index === 0) context.moveTo(point.x, point.y);
      else context.lineTo(point.x, point.y);
    });
    context.lineTo(points[points.length - 1].x, height);
    context.lineTo(points[0].x, height);
    context.closePath();
    const gradient = context.createLinearGradient(0, 0, 0, height);
    gradient.addColorStop(0, "rgba(103, 230, 171, .16)");
    gradient.addColorStop(1, "rgba(103, 230, 171, 0)");
    context.fillStyle = gradient;
    context.fill();

    context.beginPath();
    points.forEach((point, index) => {
      if (index === 0) context.moveTo(point.x, point.y);
      else context.lineTo(point.x, point.y);
    });
    context.strokeStyle = "#67e6ab";
    context.lineWidth = 2;
    context.stroke();
  }

  const latest = points[points.length - 1];
  context.beginPath();
  context.arc(latest.x, latest.y, 3, 0, Math.PI * 2);
  context.fillStyle = "#a3f4ca";
  context.fill();
}

async function runTest() {
  if (requestInProgress) return;
  requestInProgress = true;
  elements.testButton.disabled = true;
  elements.latencyMessage.textContent = "Mengukur waktu respons…";

  try {
    const endpoint = getEndpoint();
    endpoint.searchParams.set("_edge_ping", String(Date.now()));
    const controller = new AbortController();
    const timeoutId = window.setTimeout(() => controller.abort(), TIMEOUT_MS);
    const startedAt = performance.now();
    try {
      await fetch(endpoint, {
        method: "GET",
        mode: "no-cors",
        cache: "no-store",
        signal: controller.signal,
      });
    } finally {
      window.clearTimeout(timeoutId);
    }

    const latency = Math.max(0, Math.round(performance.now() - startedAt));
    recordSample(latency);
    elements.latencyValue.textContent = latency;
    elements.latencyMessage.textContent = latency <= 8 ? "Memenuhi sasaran 8 ms" : "Di atas sasaran 8 ms";
    elements.meterFill.style.width = `${Math.min(100, (latency / 100) * 100)}%`;
    setStatus(monitoring ? "running" : "idle", monitoring ? "MONITOR AKTIF" : "TES SELESAI");
  } catch (error) {
    recordSample(null);
    elements.latencyValue.textContent = "--";
    elements.latencyMessage.textContent = error.name === "AbortError" ? "Waktu permintaan habis" : error.message;
    elements.meterFill.style.width = "0";
    setStatus(monitoring ? "running" : "error", monitoring ? "MONITOR AKTIF" : "TES GAGAL");
  } finally {
    requestInProgress = false;
    elements.testButton.disabled = false;
  }
}

function toggleMonitoring() {
  monitoring = !monitoring;
  if (monitoring) {
    elements.monitorButton.innerHTML = '<span class="button-icon" aria-hidden="true">Ⅱ</span> Hentikan monitor';
    setStatus("running", "MONITOR AKTIF");
    runTest();
    timerId = window.setInterval(runTest, POLL_INTERVAL);
  } else {
    window.clearInterval(timerId);
    elements.monitorButton.innerHTML = '<span class="button-icon" aria-hidden="true">▶</span> Mulai monitor';
    setStatus("idle", "MONITOR DIHENTIKAN");
  }
}

elements.testButton.addEventListener("click", runTest);
elements.monitorButton.addEventListener("click", toggleMonitoring);
window.addEventListener("resize", drawChart);
updateClock();
window.setInterval(updateClock, 1000);
drawChart();
