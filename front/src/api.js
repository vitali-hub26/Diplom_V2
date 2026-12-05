let csrf;
export async function api(path, method = "GET", body) {
  const headers = {};
  if (method !== "GET") {
    if (!csrf) csrf = await api("/csrf");
    headers[csrf.header] = csrf.token;
  }
  if (
    body &&
    !(body instanceof FormData) &&
    !(body instanceof URLSearchParams)
  ) {
    headers["Content-Type"] = "application/json";
    body = JSON.stringify(body);
  }
  const r = await fetch("/api" + path, {
    method,
    headers,
    body,
    credentials: "same-origin",
  });
  if (!r.ok) {
    const detail = await r.json().catch(() => ({}));
    const message =
      detail.detail ||
      {
        401: "Проверьте логин и пароль или войдите снова",
        403: "Действие недоступно. Обновите страницу и повторите попытку.",
        409: "Логин недоступен",
        429: "Слишком много попыток. Повторите позже.",
        502: "Сервер запускается или временно недоступен.",
        413: "Максимальный размер файла — 20 МБ",
      }[r.status] ||
      "Проверьте введённые данные";
    const err = new Error(message);
    err.status = r.status;
    csrf = null;
    throw err;
  }
  if (path === "/login" || path === "/logout") csrf = null;
  return r.headers.get("content-type")?.includes("json") ? r.json() : null;
}
export function csv(rows) {
  const quote = (x) =>
    '"' +
    String(x ?? "")
      .replace(/^[=+@\-\t\r]/, "'$&")
      .replaceAll('"', '""') +
    '"';
  const blob = new Blob(
    ["\ufeff" + rows.map((row) => row.map(quote).join(";")).join("\r\n")],
    { type: "text/csv;charset=utf-8" },
  );
  const url = URL.createObjectURL(blob),
    a = document.createElement("a");
  a.href = url;
  a.download = "Отчёт.csv";
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 2000);
}
