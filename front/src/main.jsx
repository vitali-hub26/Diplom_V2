import React, { useEffect, useState } from "react";
import { createRoot } from "react-dom/client";
import { api } from "./api";
import { date, roles, options, Fields, Modal, Empty } from "./ui";
import { ProjectView } from "./project";
import "./style.css";

function Brand() {
  return (
    <div className="brand">
      <b className="symbol">Ф</b>Форма<span> / Бюро</span>
    </div>
  );
}
function App() {
  const [home, setHome] = useState(),
    [detail, setDetail] = useState(null),
    [screen, setScreen] = useState("Проекты"),
    [tab, setTab] = useState("Задачи"),
    [dialog, show] = useState(null),
    [error, fail] = useState(""),
    [search, setSearch] = useState("");
  const generation = React.useRef(0);
  async function load(id) {
    const request = ++generation.current;
    const h = await api("/home");
    const d = id ? await api("/projects/" + id) : null;
    if (request === generation.current) {
      setHome(h);
      setDetail(d);
    }
  }
  useEffect(() => {
    load().catch((e) => {
      if (e.status !== 401) fail(e.message);
      setHome(null);
    });
  }, []);
  const activeUser = home?.user.id,
    activeProject = detail?.project.id;
  useEffect(() => {
    if (!activeUser || dialog) return;
    const timer = setInterval(() => {
      if (document.visibilityState === "visible")
        load(activeProject).catch((e) => {
          if (e.status === 401) {
            setHome(null);
            setDetail(null);
          } else fail(e.message);
        });
    }, 15000);
    return () => clearInterval(timer);
  }, [activeUser, activeProject, dialog]);
  function go(s) {
    ++generation.current;
    setScreen(s);
    setDetail(null);
    setSearch("");
    fail("");
  }
  async function open(id) {
    try {
      await load(id);
      setTab("Задачи");
      setScreen("Проекты");
    } catch (e) {
      fail(e.message);
    }
  }
  function form(title, fields, save, id = detail?.project.id) {
    show({
      title,
      fields,
      onSave: async (v, fd) => {
        await save(v, fd);
        await load(id);
        show(null);
      },
    });
  }
  function plan(p) {
    form(
      p ? "Параметры проекта" : "Новый проект",
      [
        ["title", "Объект проектирования", "text", p?.title],
        ["customer", "Заказчик", "text", p?.customer],
        ["contractNo", "Номер договора", "text", p?.contractNo],
        [
          "engineer",
          "Главный инженер",
          "select",
          p?.engineer.id,
          options(home.staff.filter((s) => s.job === "GIP")),
        ],
        ["deadline", "Договорный срок", "date", p?.deadline],
      ],
      (v) => api(p ? "/projects/" + p.id : "/projects", p ? "PUT" : "POST", v),
    );
  }
  if (home === undefined) return <main>Загрузка…</main>;
  if (home === null)
    return (
      <div className="login">
        <div className="loginCard">
          <Brand />
          <h1>Вход в бюро</h1>
          <Fields
            button="Войти"
            fields={[
              ["username", "Логин"],
              ["password", "Пароль", "password"],
            ]}
            onSave={async (v) => {
              await api("/login", "POST", new URLSearchParams(v));
              await load();
              fail("");
            }}
          />
          {error && <p role="alert">{error}</p>}
        </div>
      </div>
    );
  const { user, projects, notices } = home,
    unread = notices.filter((n) => !n.seen).length;
  return (
    <div className="layout">
      <aside>
        <Brand />
        <nav>
          {[
            "Проекты",
            "Уведомления",
            ...(user.job === "ADMIN" ? ["Сотрудники"] : []),
          ].map((s, i) => (
            <button
              key={s}
              className={screen === s ? "active" : ""}
              onClick={() => go(s)}
            >
              <span>{["▦", "◷", "♙"][i]}</span>
              {s}
              {s === "Уведомления" && unread > 0 && <small>{unread}</small>}
            </button>
          ))}
        </nav>
        <div className="profile">
          <b>{user.name}</b>
          <small>{roles[user.job]}</small>
          <button
            className="quiet"
            onClick={async () => {
              try {
                await api("/logout", "POST");
                go("Проекты");
                setHome(null);
              } catch (e) {
                fail(e.message);
              }
            }}
          >
            Выйти
          </button>
        </div>
      </aside>
      <main>
        <div className="crumb">
          Проектное бюро <span>/</span> {screen}
          {detail && " / " + detail.project.contractNo}
        </div>
        {error && (
          <p className="error" role="alert">
            {error}
          </p>
        )}
        {screen === "Проекты" && !detail && (
          <>
            <header>
              <div>
                <h1>Портфель проектов</h1>
                <p>Объекты, команда и договорные сроки</p>
              </div>
              {user.job === "MANAGER" && (
                <button onClick={() => plan()}>＋ Новый проект</button>
              )}
            </header>
            <div className="stats">
              {[
                ["Проектов в портфеле", projects.length],
                [
                  "Ответственных ГИПов",
                  new Set(projects.map((p) => p.engineer.id)).size,
                ],
                ["Новых уведомлений", unread],
              ].map(([k, v]) => (
                <section key={k}>
                  <small>{k}</small>
                  <strong>{String(v).padStart(2, "0")}</strong>
                </section>
              ))}
            </div>
            <div className="bar">
              <h2>Реестр проектов</h2>
              <input
                placeholder="Поиск по объекту или заказчику"
                aria-label="Поиск проектов"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
              />
            </div>
            <div className="cards">
              {projects
                .filter((p) =>
                  (p.title + " " + p.customer)
                    .toLowerCase()
                    .includes(search.toLowerCase()),
                )
                .map((p) => (
                  <button
                    className="projectCard"
                    key={p.id}
                    onClick={() => open(p.id)}
                  >
                    <small>ДОГОВОР · {p.contractNo}</small>
                    <h2>{p.title}</h2>
                    <p>{p.customer}</p>
                    <footer>
                      <span>{p.engineer.name}</span>
                      <b>{date(p.deadline)} ↗</b>
                    </footer>
                  </button>
                ))}
            </div>
            {!projects.length && (
              <Empty>
                Пока нет доступных проектов. Руководитель может создать проект и
                назначить команду.
              </Empty>
            )}
            {!!projects.length &&
              !projects.some((p) =>
                (p.title + " " + p.customer)
                  .toLowerCase()
                  .includes(search.toLowerCase()),
              ) && <Empty>Совпадений нет.</Empty>}
          </>
        )}
        {screen === "Проекты" && detail && (
          <ProjectView
            {...{ detail, home, tab, setTab, form, plan }}
            back={() => go("Проекты")}
            refresh={() => load(detail.project.id)}
          />
        )}
        {screen === "Уведомления" && (
          <>
            <h1>Уведомления</h1>
            {notices.length === 0 && <Empty>Новых событий пока нет.</Empty>}
            {notices.map((n) => (
              <article key={n.id}>
                <div>
                  <small>
                    {n.event.project.title} · {date(n.event.created)}
                  </small>
                  <h3>{n.event.category}</h3>
                  <p>{n.event.message}</p>
                </div>
                {!n.seen && (
                  <button
                    className="quiet"
                    onClick={async () => {
                      try {
                        await api("/notices/" + n.id + "/read", "POST");
                        await load();
                      } catch (e) {
                        fail(e.message);
                      }
                    }}
                  >
                    Прочитано
                  </button>
                )}
              </article>
            ))}
          </>
        )}
        {screen === "Сотрудники" && (
          <>
            <header>
              <h1>Сотрудники</h1>
              <button
                onClick={() =>
                  form(
                    "Новый сотрудник",
                    [
                      ["name", "Имя"],
                      ["login", "Логин"],
                      ["password", "Пароль · от 12 символов", "password"],
                      ["job", "Роль", "select", "", Object.entries(roles)],
                    ],
                    (v) => api("/accounts", "POST", v),
                  )
                }
              >
                Добавить
              </button>
            </header>
            {home.staff.map((s) => (
              <article key={s.id}>
                <b>{s.name}</b>
                <span>
                  {s.login} · {roles[s.job]}
                </span>
              </article>
            ))}
          </>
        )}
      </main>
      <Modal dialog={dialog} close={() => show(null)} />
    </div>
  );
}
createRoot(document.getElementById("root")).render(<App />);
