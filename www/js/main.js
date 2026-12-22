"use strict";

/* ===================== Settings ===================== */
const Y_MIN = "-5", Y_MAX = "5";
const R_MIN = "2",  R_MAX = "5";
const INCLUSIVE = true;            // whether range bounds are included
const GRAPH_CENTER = 150;          // SVG center
const GRAPH_R_PX = 100;            // R in pixels on the graph

/* ===================== Elements ===================== */
const form       = document.getElementById("point-form");
const xBoxes     = document.querySelectorAll('input[name="x"]');
const yInput     = document.getElementById("y-input");
const rInput     = document.getElementById("r-input");
const errorBox   = document.getElementById("error");
const submitBtn  = document.getElementById("submit-btn");
const resultBody = document.getElementById("results-body");
const graph      = document.getElementById("graph");

/* ===================== Exact decimal string comparison ===================== */
// Compare via BigInt so that "5.0000000000000001" is not rounded to 5
function decimalToBigInt(str, scale) {
    const negative = str.startsWith("-");
    const clean = str.replace(/^[-+]/, "");
    const [intPart, fracPart = ""] = clean.split(".");
    const digits = intPart + fracPart.padEnd(scale, "0");
    const value = BigInt(digits || "0");
    return negative ? -value : value;
}

function compareDecimal(a, b) {
    const scaleA = (a.split(".")[1] || "").length;
    const scaleB = (b.split(".")[1] || "").length;
    const scale = Math.max(scaleA, scaleB);
    const A = decimalToBigInt(a, scale);
    const B = decimalToBigInt(b, scale);
    return A < B ? -1 : A > B ? 1 : 0;
}

/* ===================== Validation ===================== */
const NUMBER_REGEX = /^[-+]?\d+(\.\d+)?$/;

function normalize(value) {
    return value.trim().replace(",", ".");
}

function validateNumber(raw, min, max, name) {
    const value = normalize(raw);
    if (value === "") {
        return { error: `Введите значение ${name}.` };
    }
    if (!NUMBER_REGEX.test(value)) {
        return { error: `${name} должно быть числом (например, 1.5).` };
    }
    const lower = compareDecimal(value, min);
    const upper = compareDecimal(value, max);
    const inRange = INCLUSIVE ? (lower >= 0 && upper <= 0) : (lower > 0 && upper < 0);
    if (!inRange) {
        const brackets = INCLUSIVE ? `[${min}; ${max}]` : `(${min}; ${max})`;
        return { error: `${name} должно быть в диапазоне ${brackets}.` };
    }
    return { value };
}

function getSelectedX() {
    const checked = Array.from(xBoxes).filter(box => box.checked);
    if (checked.length === 0) return { error: "Выберите значение X." };
    if (checked.length > 1)  return { error: "Выберите только одно значение X." };
    return { value: checked[0].value };
}

function showError(message, field) {
    errorBox.textContent = message;
    if (field) field.classList.add("invalid");
}

function clearErrors() {
    errorBox.textContent = "";
    yInput.classList.remove("invalid");
    rInput.classList.remove("invalid");
}

/* Only one X checkbox can be selected at a time */
xBoxes.forEach(box => {
    box.addEventListener("change", () => {
        if (box.checked) {
            xBoxes.forEach(other => { if (other !== box) other.checked = false; });
        }
        clearErrors();
    });
});

/* Live validation: check the field on every change (empty field is not an error while typing) */
function liveCheck(input, min, max, name) {
    clearErrors();
    if (input.value.trim() === "") return;
    const res = validateNumber(input.value, min, max, name);
    if (res.error) showError(res.error, input);
}

yInput.addEventListener("input", () => liveCheck(yInput, Y_MIN, Y_MAX, "Y"));
rInput.addEventListener("input", () => {
    liveCheck(rInput, R_MIN, R_MAX, "R");
    redrawGraph();                             // R labels and points depend on R
});

/* ===================== Results table ===================== */
let savedResults = [];                     // all results from the server, oldest first

/* Rebuilds the whole table from savedResults (newest on top) */
function renderTable() {
    resultBody.replaceChildren();
    if (savedResults.length === 0) {
        const row = document.createElement("tr");
        const td = document.createElement("td");
        td.colSpan = 6;
        td.className = "empty";
        td.textContent = "Проверок пока нет";
        row.appendChild(td);
        resultBody.appendChild(row);
        return;
    }
    savedResults.forEach(addRow);
}

function addRow(result) {
    const row = document.createElement("tr");
    const cells = [
        result.x,
        result.y,
        result.r,
        result.hit ? "Попадание" : "Промах",
        result.currentTime,
        result.executionTime
    ];
    cells.forEach((text, i) => {
        const td = document.createElement("td");
        td.textContent = text;                 // textContent protects against XSS
        if (i === 3) td.className = result.hit ? "hit" : "miss";
        row.appendChild(td);
    });
    resultBody.prepend(row);                   // newest results on top
}

/* ===================== Graph: R labels and points ===================== */
const pointsLayer = document.getElementById("points");
const tickLabels  = document.querySelectorAll("#graph .tick-label");

/* Returns the current R as a number if the R field is valid, otherwise null */
function currentR() {
    const r = validateNumber(rInput.value, R_MIN, R_MAX, "R");
    return r.error ? null : parseFloat(r.value);
}

/* Short text for a label: at most 3 digits after the point (1.5, 2.333) */
function formatLabel(value) {
    return String(Math.round(value * 1000) / 1000);
}

/* Each label has data-k = -1, -0.5, 0.5 or 1 (its position in units of R) */
function updateLabels(r) {
    tickLabels.forEach(label => {
        const k = parseFloat(label.dataset.k);
        if (r === null) {
            label.textContent = label.dataset.text;          // "R", "R/2", "-R/2", "-R"
        } else {
            label.textContent = formatLabel(k * r);          // e.g. R = 3 -> "3", "1.5", "-1.5", "-3"
        }
    });
}

/* Draws one point. scaleR: the R the graph is drawn for */
function drawPoint(result, scaleR) {
    const scale = GRAPH_R_PX / scaleR;
    const circle = document.createElementNS("http://www.w3.org/2000/svg", "circle");
    circle.setAttribute("cx", GRAPH_CENTER + parseFloat(result.x) * scale);
    circle.setAttribute("cy", GRAPH_CENTER - parseFloat(result.y) * scale);
    circle.setAttribute("r", 4);
    circle.setAttribute("class", "point " + (result.hit ? "hit" : "miss"));
    pointsLayer.appendChild(circle);
}

/* Redraws labels and points.
   If R is entered, only the points checked with that R are shown;
   otherwise all points are shown, each one for its own R. */
function redrawGraph() {
    const r = currentR();
    updateLabels(r);
    pointsLayer.replaceChildren();
    savedResults.forEach(result => {
        if (r === null) {
            drawPoint(result, parseFloat(result.r));
        } else if (compareDecimal(result.r, normalize(rInput.value)) === 0) {
            drawPoint(result, r);
        }
    });
}

/* ===================== AJAX request ===================== */
/* Sends a GET request to the FastCGI server and returns the list of all saved results.
   params = {x, y, r} to check a new point, or nothing to only load the saved results. */
async function requestResults(params) {
    const query = params ? "?" + new URLSearchParams(params).toString() : "";
    const url = form.getAttribute("action") + query;

    const response = await fetch(url, {
        method: "GET",
        headers: { "Accept": "application/json" }
    });

    let data;
    try {
        data = await response.json();
    } catch (e) {
        throw new Error(`Сервер вернул некорректный ответ (HTTP ${response.status}).`);
    }

    if (!response.ok || data.error) {
        throw new Error(data.error || `Ошибка сервера (HTTP ${response.status}).`);
    }
    if (!Array.isArray(data.results)) {
        throw new Error("Сервер вернул некорректный ответ.");
    }
    return data.results;
}

/* ===================== Form submission ===================== */
form.addEventListener("submit", async (event) => {
    event.preventDefault();                    // don't reload the page (AJAX)
    clearErrors();

    const x = getSelectedX();
    if (x.error) return showError(x.error);

    const y = validateNumber(yInput.value, Y_MIN, Y_MAX, "Y");
    if (y.error) return showError(y.error, yInput);

    const r = validateNumber(rInput.value, R_MIN, R_MAX, "R");
    if (r.error) return showError(r.error, rInput);

    submitBtn.disabled = true;
    submitBtn.textContent = "Отправка...";

    try {
        savedResults = await requestResults({ x: x.value, y: y.value, r: r.value });
        renderTable();
        redrawGraph();
    } catch (err) {
        showError(err.message || "Не удалось связаться с сервером.");
    } finally {
        submitBtn.disabled = false;
        submitBtn.textContent = "Проверить";
    }
});

form.addEventListener("reset", () => {
    clearErrors();
    setTimeout(redrawGraph, 0);                // fields are cleared right after this event
});

/* ===================== Load saved results on page load ===================== */
document.addEventListener("DOMContentLoaded", async () => {
    redrawGraph();                             // empty graph with "R" labels first
    try {
        savedResults = await requestResults(); // ask the server for the saved results
        renderTable();
        redrawGraph();
    } catch (err) {
        showError("Не удалось загрузить результаты: " + err.message);
    }
});
