import React, { useState } from "react";
import { api, csv } from "./api";
import { date, today, options, Tag, Empty } from "./ui";
const choices = (list) => list.map((x) => [x, x]);
function Log({ entries }) {
  return entries.length ? (
    entries.map((e) => (
      <article key={e.id}>
        <div>
          <small>
            {date(e.created)} · {e.author.name} · {e.category}
          </small>
          <p>{e.message}</p>
          {e.document && <small>{e.document.designation}</small>}
        </div>
      </article>
    ))
  ) : (
    <Empty>Записей пока нет.</Empty>
  );
}
function Report({ detail }) {
  const [type, setType] = useState("Сроки задач"),
    [from, start] = useState(""),
    [to, end] = useState("");
  const [result, setResult] = useState(null),
    [error, setError] = useState(""),
    [busy, setBusy] = useState(false);
  const key = JSON.stringify([detail.project.id, type, from, to]);
  const current = result?.key === key ? result : null;
  async function generate() {
    setError("");
    setBusy(true);
    try {
      const data = await api(
        "/projects/" + detail.project.id + "/reports",
        "POST",
        { kind: type, from: from || null, to: to || null },
      );
      setResult({ ...data, key });
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  const headers = current?.headers || [],
    rows = current?.rows || [];
  const invalid = from && to && from > to;
  return (
    <>
      <h2>Отчёт по проекту</h2>
      <div className="filters">
        <label>
          Тип отчёта
          <select value={type} onChange={(e) => setType(e.target.value)}>
            {["Сроки задач", "Загрузка сотрудников", "Реестр версий"].map(
              (x) => (
                <option key={x}>{x}</option>
              ),
            )}
          </select>
        </label>
        <label>
          С даты
          <input
            type="date"
            value={from}
            onChange={(e) => start(e.target.value)}
          />
        </label>
        <label>
          По дату
          <input type="date" value={to} onChange={(e) => end(e.target.value)} />
        </label>
        <button disabled={invalid || busy} onClick={generate}>
          Сформировать
        </button>
        {current && (
          <button className="quiet" onClick={() => csv([headers, ...rows])}>
            Скачать CSV
          </button>
        )}
      </div>
      <p>
        {type === "Реестр версий"
          ? "Период по дате загрузки версии"
          : "Период по плановому сроку задачи"}
      </p>
      {error && <p className="error">{error}</p>}
      {invalid ? (
        <p className="error">Проверьте границы периода.</p>
      ) : (
        current && (
          <div className="scroll">
            <table>
              <thead>
                <tr>
                  {headers.map((x) => (
                    <th key={x}>{x}</th>
                  ))}
                </tr>
              </thead>
              <tbody>
                {rows.map((r, i) => (
                  <tr key={i}>
                    {r.map((v, j) => (
                      <td key={j}>{v}</td>
                    ))}
                  </tr>
                ))}
              </tbody>
            </table>
            {!rows.length && <Empty>За выбранный период записей нет.</Empty>}
          </div>
        )
      )}
    </>
  );
}
export function ProjectView({ detail, home, tab, setTab, form, plan, back }) {
  const { project: p, team, tasks, documents, versions, history } = detail;
  const uid = home.user.id,
    manager = p.manager.id === uid,
    lead = manager || p.engineer.id === uid;
  const [filter, setFilter] = useState("Все"),
    [docsFilter, setDocsFilter] = useState("Все");
  const director = home.user.job === "DIRECTOR";
  const route = "/projects/" + p.id;
  function editTask(t) {
    form(
      t ? "Изменить задачу" : "Новая задача",
      [
        ["title", "Название", "text", t?.title],
        ["section", "Раздел документации", "text", t?.section],
        [
          "requirements",
          "Требования к результату",
          "textarea",
          t?.requirements,
        ],
        [
          "assignee",
          "Исполнитель",
          "select",
          t?.assignee.id,
          options(team.map((m) => m.person)),
        ],
        ["deadline", "Плановый срок", "date", t?.deadline],
      ],
      (v) =>
        api(t ? "/tasks/" + t.id : route + "/tasks", t ? "PUT" : "POST", v),
    );
  }
  function upload(t, d) {
    const fields = d
      ? []
      : [
          ["title", "Название документа"],
          ["designation", "Обозначение"],
          [
            "kind",
            "Вид",
            "select",
            t ? "Проектная" : "Техническое задание",
            choices([
              "Проектная",
              "Рабочая",
              "Смета",
              "Исходные данные",
              "Техническое задание",
            ]),
          ],
        ];
    form(
      d ? "Добавить редакцию" : "Зарегистрировать документ",
      [
        ...fields,
        ["label", "Обозначение версии", "text", d ? "" : "Р01"],
        ["file", "Файл · до 20 МБ", "file"],
      ],
      (_, fd) => {
        if (d) fd.set("document", d.id);
        if (t) fd.set("task", t.id);
        return api(route + "/documents", "POST", fd);
      },
    );
  }
  function review(v, approve) {
    form(
      approve ? "Подтвердить согласование" : "Вернуть на доработку",
      approve ? [] : [["remark", "Замечание", "textarea"]],
      (x) =>
        api("/versions/" + v.id + "/review", "POST", {
          approve,
          remark: x.remark || "",
        }),
    );
  }
  const overdue = (t) => t.deadline < today() && t.status !== "Выполнена";
  const filtered = tasks.filter(
    (t) =>
      filter === "Все" ||
      (filter === "Мои" ? t.assignee.id === uid : overdue(t)),
  );
  return (
    <>
      <button className="back" onClick={back}>
        ← Реестр проектов
      </button>
      <header>
        <div>
          <h1>{p.title}</h1>
          <p>
            {p.customer} · Договор {p.contractNo} · До {date(p.deadline)}
          </p>
        </div>
        {manager && (
          <button className="quiet" onClick={() => plan(p)}>
            Параметры
          </button>
        )}
      </header>
      <div className="stats">
        {[
          ["Задачи", tasks.length],
          ["Просрочено", tasks.filter(overdue).length],
          ["Документы", documents.length],
        ].map(([k, v]) => (
          <section key={k}>
            <small>{k}</small>
            <strong>{v}</strong>
          </section>
        ))}
      </div>
      <div className="tabs">
        {[
          "Задачи",
          "Документы",
          "Команда",
          "Изменения",
          "История",
          ...(lead || director ? ["Выпуск", "Отчёты"] : []),
        ].map((k) => (
          <button
            key={k}
            className={tab === k ? "selected" : ""}
            onClick={() => setTab(k)}
          >
            {k}
          </button>
        ))}
      </div>
      {tab === "Задачи" && (
        <>
          <div className="bar">
            <select
              aria-label="Фильтр задач"
              value={filter}
              onChange={(e) => setFilter(e.target.value)}
            >
              {["Все", "Мои", "Просроченные"].map((k) => (
                <option key={k}>{k}</option>
              ))}
            </select>
            {lead && (
              <button
                disabled={!team.length}
                title={
                  !team.length ? "Сначала добавьте исполнителя в команду" : ""
                }
                onClick={() => editTask()}
              >
                ＋ Задача
              </button>
            )}
          </div>
          {!filtered.length && (
            <Empty>
              {team.length
                ? "По этому фильтру задач нет."
                : "Для назначения первой задачи добавьте исполнителя на вкладке «Команда»."}
            </Empty>
          )}
          {filtered.map((t) => (
            <details key={t.id}>
              <summary>
                <span>
                  <small>
                    {t.section} · {t.assignee.name}
                  </small>
                  <b>{t.title}</b>
                </span>
                <span>
                  {overdue(t) && <Tag>Просрочена</Tag>} <Tag>{t.status}</Tag>{" "}
                  <small>{date(t.deadline)}</small>
                </span>
              </summary>
              <div className="inside">
                <p>{t.requirements}</p>
                {(lead || t.assignee.id === uid) && (
                  <div className="actions">
                    <button onClick={() => upload(t)}>
                      Загрузить результат
                    </button>
                    <button
                      className="quiet"
                      onClick={() =>
                        form(
                          "Обновить статус",
                          [
                            [
                              "text",
                              "Статус",
                              "select",
                              "",
                              choices([
                                "В работе",
                                "Проблема",
                                ...(lead ? ["Выполнена"] : []),
                              ]),
                            ],
                          ],
                          (v) => api("/tasks/" + t.id + "/status", "POST", v),
                        )
                      }
                    >
                      Статус
                    </button>
                    <button
                      className="quiet"
                      onClick={() =>
                        form(
                          "Комментарий к задаче",
                          [
                            [
                              "text",
                              "Комментарий или причина задержки",
                              "textarea",
                            ],
                          ],
                          (v) => api("/tasks/" + t.id + "/comments", "POST", v),
                        )
                      }
                    >
                      Комментарий
                    </button>
                    {lead && (
                      <button className="quiet" onClick={() => editTask(t)}>
                        Изменить назначение
                      </button>
                    )}
                  </div>
                )}
                <Log entries={history.filter((e) => e.task?.id === t.id)} />
              </div>
            </details>
          ))}
        </>
      )}
      {tab === "Команда" && (
        <>
          <div className="bar">
            <h2>Участники проекта</h2>
            {manager && (
              <button
                onClick={() =>
                  form(
                    "Назначить специалиста",
                    [
                      [
                        "person",
                        "Сотрудник",
                        "select",
                        "",
                        options(home.staff.filter((s) => s.job === "WORKER")),
                      ],
                      ["specialty", "Роль в проекте"],
                    ],
                    (v) => api(route + "/team", "POST", v),
                  )
                }
              >
                ＋ Участник
              </button>
            )}
          </div>
          {[
            [p.manager, "Руководитель проекта"],
            [p.engineer, "Главный инженер проекта"],
            ...team.map((m) => [m.person, m.specialty]),
          ].map(([s, r]) => (
            <article key={s.id}>
              <b>{s.name}</b>
              <span>{r}</span>
            </article>
          ))}
        </>
      )}
      {tab === "Документы" && (
        <>
          <div className="bar">
            <select
              aria-label="Статус документа"
              value={docsFilter}
              onChange={(e) => setDocsFilter(e.target.value)}
            >
              {["Все", "На проверке", "На доработку", "Согласован"].map((k) => (
                <option key={k}>{k}</option>
              ))}
            </select>
            {lead && <button onClick={() => upload()}>＋ Документ</button>}
          </div>
          {!documents.filter(
            (d) =>
              docsFilter === "Все" ||
              versions.find((v) => v.document.id === d.id)?.status ===
                docsFilter,
          ).length && <Empty>Документов по выбранному фильтру нет.</Empty>}
          {documents.map((d) => {
            const rev = versions.filter((v) => v.document.id === d.id),
              latest = rev[0];
            if (docsFilter !== "Все" && docsFilter !== latest?.status)
              return null;
            return (
              <details key={d.id}>
                <summary>
                  <span>
                    <small>
                      {d.kind} · {d.designation}
                    </small>
                    <b>{d.title}</b>
                  </span>
                  <Tag>{latest?.status}</Tag>
                </summary>
                <div className="inside">
                  <p>
                    {d.task ? "Задача · " + d.task.title : "Документ проекта"} ·{" "}
                    {d.author.name}
                  </p>
                  <div className="actions">
                    {(lead ||
                      d.author.id === uid ||
                      d.task?.assignee.id === uid) && (
                      <button onClick={() => upload(null, d)}>
                        Новая редакция
                      </button>
                    )}
                    {lead && latest?.status === "На проверке" && (
                      <>
                        <button
                          className="quiet"
                          onClick={() => review(latest, true)}
                        >
                          Согласовать
                        </button>
                        <button
                          className="quiet"
                          onClick={() => review(latest, false)}
                        >
                          На доработку
                        </button>
                      </>
                    )}
                  </div>
                  {rev.map((v) => (
                    <article key={v.id}>
                      <div>
                        <b>
                          Ред. {v.revision} · {v.label}
                        </b>
                        <p>
                          {v.status} · {v.uploader.name} · {date(v.created)}
                        </p>
                        {v.reviewer && (
                          <small>
                            Проверил: {v.reviewer.name} · {date(v.reviewed)}
                          </small>
                        )}
                        {v.remark && (
                          <p>
                            Замечание: {v.remark} ·{" "}
                            {v.resolvedByRevision
                              ? "Устранено в редакции " + v.resolvedByRevision
                              : "Открыто"}
                          </p>
                        )}
                      </div>
                      <a href={"/api/versions/" + v.id + "/file"}>
                        {v.filename} ↓
                      </a>
                    </article>
                  ))}
                </div>
              </details>
            );
          })}
        </>
      )}
      {tab === "Изменения" && (
        <>
          <div className="bar">
            <h2>Журнал изменений</h2>
            {!director && (
              <button
                onClick={() =>
                  form(
                    "Зарегистрировать изменение",
                    [
                      [
                        "document",
                        "Затронутый документ",
                        "select",
                        "all",
                        [
                          ["all", "Весь проект"],
                          ...options(documents, "title"),
                        ],
                      ],
                      ["text", "Описание и последствия", "textarea"],
                    ],
                    (v) =>
                      api(
                        route +
                          "/changes" +
                          (v.document === "all"
                            ? ""
                            : "?document=" + v.document),
                        "POST",
                        { text: v.text },
                      ),
                  )
                }
              >
                ＋ Изменение
              </button>
            )}
          </div>
          <Log entries={history.filter((e) => e.category === "Изменение")} />
        </>
      )}
      {tab === "История" && <Log entries={history} />}
      {tab === "Выпуск" && (
        <>
          <div className="bar">
            <h2>Комплекты для заказчика</h2>
            {manager && (
              <button
                onClick={() =>
                  form(
                    "Выпустить согласованную документацию",
                    [["text", "Получатель", "text", p.customer]],
                    (v) => api(route + "/issues", "POST", v),
                  )
                }
              >
                Выпустить комплект
              </button>
            )}
          </div>
          {!detail.issues.length && (
            <Empty>
              После согласования всех проектных, рабочих и сметных документов
              руководитель может выпустить комплект.
            </Empty>
          )}
          {detail.issues.map((i) => (
            <article key={i.id}>
              <div>
                <b>Комплект №{i.id}</b>
                <p>
                  {i.recipient} · {date(i.created)}
                </p>
              </div>
              <a href={"/api/issues/" + i.id + "/zip"}>Скачать ZIP</a>
            </article>
          ))}
        </>
      )}
      {tab === "Отчёты" && (lead || director) && <Report detail={detail} />}
    </>
  );
}
