import React, { useState } from "react";
export const roles = {
  MANAGER: "Руководитель",
  GIP: "Главный инженер",
  WORKER: "Исполнитель",
  ADMIN: "Администратор",
  DIRECTOR: "Руководитель организации",
};
export const date = (s) =>
  s ? new Date(s.slice(0, 10) + "T12:00:00").toLocaleDateString("ru-RU") : "—";
export const today = () => new Date().toLocaleDateString("sv-SE");
export const options = (arr, key = "name") => arr.map((x) => [x.id, x[key]]);
export function Tag({ children }) {
  return (
    <span
      className={
        "tag " +
        (["Согласован", "Выполнена"].includes(children)
          ? "green"
          : ["На доработку", "Проблема", "Просрочена"].includes(children)
            ? "red"
            : "")
      }
    >
      {children}
    </span>
  );
}
export function Empty({ children }) {
  return <p className="empty">{children}</p>;
}
export function Fields({ fields, onSave, button = "Сохранить", cancel }) {
  const [busy, setBusy] = useState(false),
    [error, setError] = useState("");
  async function submit(e) {
    e.preventDefault();
    const form = e.currentTarget,
      values = new FormData(form);
    setBusy(true);
    setError("");
    try {
      await onSave(Object.fromEntries(values), values);
      form.reset();
    } catch (err) {
      setError(err.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <form className="fields" onSubmit={submit}>
      {fields.map(([name, label, type = "text", value = "", opts]) => (
        <label key={name}>
          {label}
          {type === "select" ? (
            <select name={name} defaultValue={value} required>
              {!value && <option value="">Выберите…</option>}
              {opts.map(([id, text]) => (
                <option key={id} value={id}>
                  {text}
                </option>
              ))}
            </select>
          ) : type === "textarea" ? (
            <textarea
              name={name}
              defaultValue={value}
              required
              maxLength={1500}
            />
          ) : (
            <input
              name={name}
              type={type}
              defaultValue={type === "file" ? undefined : value}
              required
              maxLength={type === "password" ? 64 : 180}
            />
          )}
        </label>
      ))}
      {error && (
        <p role="alert" className="error">
          {error}
        </p>
      )}
      <div className="actions">
        <button disabled={busy}>{busy ? "Сохранение…" : button}</button>
        {cancel && (
          <button type="button" className="quiet" onClick={cancel}>
            Отмена
          </button>
        )}
      </div>
    </form>
  );
}
export function Modal({ dialog, close }) {
  React.useEffect(() => {
    const fn = (e) => {
      if (e.key === "Escape") close();
    };
    window.addEventListener("keydown", fn);
    return () => window.removeEventListener("keydown", fn);
  }, [close]);
  if (!dialog) return null;
  return (
    <div className="overlay">
      <section
        role="dialog"
        aria-modal="true"
        aria-label={dialog.title}
        className="modal"
      >
        <header>
          <h2>{dialog.title}</h2>
          <button className="quiet" aria-label="Закрыть" onClick={close}>
            ×
          </button>
        </header>
        <Fields {...dialog} cancel={close} />
      </section>
    </div>
  );
}
