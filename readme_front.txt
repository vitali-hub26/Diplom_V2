КЛИЕНТ — WebStorm и Git Bash

1. Установите Node.js 22 LTS и Git for Windows. Проверьте node -v, npm -v и git --version в Git Bash.
2. В WebStorm выберите File → Open → каталог front, где расположен package.json. Выберите установленный Node.js как интерпретатор JavaScript / Node.js.
3. В терминале WebStorm, в каталоге front, выполните npm ci. Будут установлены версии из package-lock.json.
4. Запустите Spring Boot по readme_back.txt на порту 8080. Выполните npm run dev в терминале WebStorm или запустите сценарий dev в окне npm. Откройте адрес Local из вывода Vite (обычно http://localhost:5173). В HTTP-режиме разработки используйте только тестовые пароли и COOKIE_SECURE=false на backend. В режиме разработки Vite пересылает /api на localhost:8080 и сохраняет единый origin для браузера.
5. Для проверки поставочной сборки выполните npm run build. Файлы появятся в dist. Для совместного запуска этой сборки и API используйте docker compose из корня согласно README.md.
6. Работа с указанным в задании репозиторием. В Git Bash выполните:

git clone https://github.com/vitali-hub26/Diplom_V2.git
cd Diplom_V2
git switch -c feature/project-bureau

7. Скопируйте содержимое каталога Diplom_V2 из поставки в полученную рабочую копию, включая .gitignore и .env.example. Существующий файл задания и каталог .git сохраните. Команды для проверки и публикации из своей учётной записи:

git status --short
git add .
git diff --cached --stat
git commit -m "Добавить систему проектно-сметного бюро на React и Spring Boot"
git push -u origin feature/project-bureau

Проверьте, что локальный .env, пароли, загруженные файлы, target, dist и node_modules исключены из коммита. На GitHub откройте pull request из новой ветки. Публикация требует права записи в репозиторий.
