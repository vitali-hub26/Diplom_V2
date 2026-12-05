import React, { useEffect, useState } from "react";
import { api } from "./api";

const pages = { home: "Главная", about: "О компании", services: "Услуги", projects: "Проекты", contacts: "Контакты" };
const services = [
  ["01", "Архитектурное проектирование", "Концепции, планировочные решения, архитектурные разделы проектной и рабочей документации."],
  ["02", "Конструктивные решения", "Расчёт несущих конструкций, чертежи, спецификации и координация смежных разделов."],
  ["03", "Сметная документация", "Определение стоимости работ, ведомости объёмов, подготовка и проверка смет."],
  ["04", "Управление проектами", "Планирование сроков, распределение задач, контроль версий и согласование материалов."],
  ["05", "Инженерные системы", "Координация решений по внутренним и наружным инженерным сетям."],
  ["06", "Авторское сопровождение", "Поддержка проектных решений, фиксация замечаний и выпуск актуальной документации."],
];
const projects = [
  ["ПР-024", "Реконструкция набережной", "Городская инфраструктура", "Конструкции · благоустройство", "В проектировании", "water"],
  ["ПР-031", "Деловой центр «Север»", "Коммерческая недвижимость", "Архитектура · инженерные сети", "В проектировании", "tower"],
  ["ПР-018", "Жилой квартал «Горизонт»", "Жилая недвижимость", "Архитектура · сметы", "Концепция", "blocks"],
];
const flow = [["01", "Исходные данные"], ["02", "Проектные решения"], ["03", "Проверка и согласование"], ["04", "Выпуск документации"]];
function currentPage() { const key = location.hash.slice(1); return key in pages ? key : "home"; }
function Brand() { return <a className="public-brand" href="#home"><span className="public-mark" aria-hidden="true"><i/><i/><i/><i/></span> ФОРМА <small>ПРОЕКТНОЕ БЮРО</small></a>; }
function Drawing({ type = "tower" }) {
  return <svg viewBox="0 0 320 180" role="img" aria-label="Схематический эскиз объекта" className="drawing">
    <defs><pattern id={'grid-'+type} width="20" height="20" patternUnits="userSpaceOnUse"><path d="M20 0H0V20" fill="none" stroke="#303943" strokeWidth="1"/></pattern></defs>
    <rect width="320" height="180" fill={'url(#grid-'+type+')'}/>
    <g fill="none" stroke="#f0b90b" strokeWidth="1.5" strokeLinejoin="round">
    {type === "water" ? <><path d="M22 133L108 85 292 85 211 135Z M22 133v17h190l80-48V85 M108 85V69h184 M50 119l40 1m12-29v37m60-43v39m65-39v39"/><path d="M15 160h110m28 0h150M19 48h260" strokeDasharray="5 5"/></> : type === "blocks" ? <><path d="M35 145V72l60-30 70 30v73zM95 42v103M165 145V95l55-28 65 28v50zM220 67v78M35 96l60-29 70 29M35 120l60-29 70 29M165 117l55-28 65 28"/></> : <><path d="M67 149V39l77-21 91 33v98zM144 18v131M235 51l37 17v81h-37M67 58l77-20 91 33M67 80l77-20 91 33M67 102l77-20 91 33M67 124l77-20 91 33M95 32v117M121 24v125M173 29v120M204 40v109"/></>}
    <path d="M20 151H300M20 158H300M20 148v14m280-14v14" stroke="#848e9c"/></g><text x="20" y="173" fontSize="9" fill="#848e9c">ФОРМА / КОНЦЕПТУАЛЬНАЯ СХЕМА</text>
  </svg>;
}
function ServiceCards({ all = false }) {return <div className="public-grid">{services.slice(0, all ? 6 : 3).map(([n,title,desc])=><section className="public-card" key={n}><span className="eyebrow">РАЗДЕЛ / {n}</span><h3>{title}</h3><p>{desc}</p></section>)}</div>;}
function ProjectCards() {return <div className="public-grid">{projects.map(([id,title,kind,desc,status,type])=><section className="public-card project-public" key={id}><Drawing type={type}/><div className="project-public-body"><div className="public-meta"><small>{id} · {kind}</small><span className="public-status">{status}</span></div><h3>{title}</h3><p>{desc}</p></div></section>)}</div>;}
function AuthDialog({ mode, close, change, onLogin }) {
  const register = mode === "register";
  const [busy, setBusy] = useState(false), [error,setError] = useState(""), [message,setMessage] = useState("");
  const [login,setLogin] = useState("");
  useEffect(()=>{setError("");},[mode]);
  useEffect(()=>{ const escape=e=>{if(e.key==="Escape"&&!busy)close();};window.addEventListener("keydown",escape);return()=>window.removeEventListener("keydown",escape);},[busy,close]);
  async function submit(e) {
    e.preventDefault(); if(busy)return;
    const form=e.currentTarget, values=Object.fromEntries(new FormData(form));
    setError("");setBusy(true);
    try {
      if(register){
        if(values.password!==values.confirm) throw new Error("Пароли не совпадают");
        if(new TextEncoder().encode(values.password).length>72) throw new Error("Пароль должен содержать не более 72 байт UTF-8");
        const result=await api("/register","POST",{name:values.name,login:values.login,password:values.password});
        setLogin(result.login);form.reset();setMessage("Аккаунт создан. Войдите в систему. Доступ к проектам появится после назначения руководителем.");change("login");
      } else { await onLogin({username:values.login,password:values.password}); }
    }catch(e){setError(e.message);}finally{setBusy(false);}
  }
  return <div className="overlay"><section className="modal public-auth" role="dialog" aria-modal="true" aria-labelledby="auth-title"><header><h2 id="auth-title">{register?"Регистрация":"Вход в систему"}</h2><button type="button" className="quiet" disabled={busy} onClick={close} aria-label="Закрыть">×</button></header>
  <p>{register?"Создайте учётную запись исполнителя.":"Войдите в рабочее пространство проектного бюро."}</p>
  {message&&!register&&<p className="success-message" role="status">{message}</p>}
  <form key={mode} className="fields" onSubmit={submit}>
  {register&&<label>Имя и фамилия<input name="name" autoComplete="name" required maxLength={60}/></label>}
  <label>Логин<input autoFocus name="login" value={login} onChange={e=>setLogin(e.target.value)} autoComplete="username" required minLength={3} maxLength={48} pattern={"[a-zA-Z0-9._\\-]{3,48}"}/></label>
  <label>Пароль<input name="password" type="password" autoComplete={register?"new-password":"current-password"} required minLength={register?12:undefined} maxLength={64}/></label>
  {register&&<><small>От 12 символов, не более 72 байт UTF-8.</small><label>Повторите пароль<input name="confirm" type="password" autoComplete="new-password" required minLength={12} maxLength={64}/></label></>}
  {error&&<p className="error" role="alert">{error}</p>}
  <button disabled={busy}>{busy?"Отправка…":register?"Зарегистрироваться":"Войти"}</button></form>
  <button className="public-text-button" disabled={busy} onClick={()=>change(register?"login":"register")}>{register?"Уже есть аккаунт? Войти":"Нет аккаунта? Зарегистрироваться"}</button>
  <small className="secure-label">{location.protocol === "https:" ? "Защищённое соединение HTTPS · локальный стенд" : "Режим разработки HTTP · не используйте реальные пароли"}</small></section></div>;
}
export function PublicSite({ onLogin,error }) {
  const [page,setPage]=useState(currentPage), [mode,setMode]=useState(null);
  useEffect(()=>{const update=()=>{setPage(currentPage());window.scrollTo(0,0);};window.addEventListener("hashchange",update);return()=>window.removeEventListener("hashchange",update);},[]);
  useEffect(()=>{document.title=pages[page]+" — Форма | Проектное бюро";},[page]);
  const title=(kicker,heading,desc)=><div className="public-page-title"><span className="eyebrow">{kicker}</span><h1>{heading}</h1><p>{desc}</p></div>;
  return <div className="public-site"><header className="public-header"><div className="public-header-inner"><Brand/><nav aria-label="Навигация по сайту">{Object.entries(pages).map(([key,name])=><a key={key} href={'#'+key} aria-current={page===key?"page":undefined}>{name}</a>)}</nav><div className="public-actions"><button className="quiet" onClick={()=>setMode("login")}>Войти</button><button onClick={()=>setMode("register")}>Зарегистрироваться</button></div></div></header>
  <main className="public-main">
  {error&&<p role="alert" className="error">{error}</p>}
  {page==="home"&&<><section className="public-hero"><div><span className="eyebrow"><i className="live-dot"/> ПРОЕКТИРОВАНИЕ · СМЕТЫ · УПРАВЛЕНИЕ</span><h1>Проектируем <em>будущее.</em><br/>Управляем результатом.</h1><p>Проектно-сметное бюро «Форма» — единое пространство для инженерных решений, подготовки документации и координации команд.</p><div className="public-actions hero-actions"><a className="public-button" href="#services">Наши услуги ↗</a><a className="public-button secondary" href="#projects">Смотреть проекты</a></div><small>Демонстрационный сайт учебного проекта</small></div><section className="hero-board"><div className="public-meta"><span className="eyebrow">ПОРТФЕЛЬ / ДЕМО</span><span className="public-status">● Активен</span></div><Drawing type="hero"/><h3>Деловой центр «Север»</h3><p>Архитектура · Конструкции · Инженерные системы</p><div className="board-metrics"><div><small>Объекты</small><strong>03</strong></div><div><small>Этапы</small><strong>04</strong></div><div><small>Направления</small><strong>06</strong></div></div></section></section><div className="public-strip">{flow.map(([n,t])=><div key={n}><small>ЭТАП {n}</small><b>{t}</b></div>)}</div><section className="public-section"><div className="public-section-head"><h2>Комплексные решения</h2><a href="#services">Все услуги →</a></div><ServiceCards/></section><section className="public-section"><div className="public-section-head"><h2>Портфель проектов</h2><a href="#projects">Все проекты →</a></div><ProjectCards/></section></>}
  {page==="about"&&<>{title("О БЮРО", "От идеи до рабочей документации", "Демонстрационная проектно-сметная организация, объединяющая архитекторов, инженеров, сметчиков и руководителей проектов.")}<div className="public-grid"><section className="public-card"><h3>Миссия</h3><p>Создавать обоснованные проектные решения и обеспечивать прозрачное взаимодействие участников.</p></section><section className="public-card"><h3>Команда</h3><p>Руководитель проекта, главный инженер, профильные специалисты и сметчики работают в едином контуре.</p></section><section className="public-card"><h3>Качество</h3><p>Проверка каждой редакции, история замечаний и выпуск согласованного комплекта.</p></section></div><section className="public-section"><h2>Как мы работаем</h2><div className="public-strip">{flow.map(([n,t])=><div key={n}><small>ЭТАП {n}</small><b>{t}</b></div>)}</div></section></>}
  {page==="services"&&<>{title("ЭКСПЕРТИЗА", "Услуги бюро", "Шесть направлений проектно-сметной деятельности — от исходных данных до выпуска комплекта.")}<ServiceCards all/></>}
  {page==="projects"&&<>{title("ПОРТФЕЛЬ", "Наши проекты", "Примеры объектов и направлений работ. Названия и статусы демонстрационные; сведения не связаны с закрытыми данными личного кабинета.")}<ProjectCards/></>}
  {page==="contacts"&&<>{title("СВЯЗЬ С БЮРО", "Контакты", "Демонстрационная контактная информация. Реальная отправка обращений не предусмотрена.")}<div className="public-grid"><section className="public-card"><span className="eyebrow">ОФИС</span><h3>Москва, Россия</h3><p>Учебный пример адреса</p></section><section className="public-card"><span className="eyebrow">ПОЧТА</span><h3>info@forma.example</h3><p>Демонстрационный адрес</p></section><section className="public-card"><span className="eyebrow">РЕЖИМ РАБОТЫ</span><h3>Пн–Пт, 09:00–18:00</h3><p>По московскому времени</p></section></div></>}
  <section className="public-cta"><div><h2>Работаете над проектом?</h2><p>Войдите в личный кабинет или создайте учётную запись исполнителя.</p></div><button onClick={()=>setMode("register")}>Создать аккаунт ↗</button></section>
  </main><footer className="public-footer"><Brand/><span>Учебный проект · Все данные демонстрационные</span><a href="#contacts">Контакты</a></footer>{mode&&<AuthDialog mode={mode} change={setMode} close={()=>setMode(null)} onLogin={onLogin}/>}</div>;
}
