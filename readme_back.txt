СЕРВЕР — IntelliJ IDEA, MySQL и Maven

1. Распакуйте поставку. Откройте Git Bash в каталоге с compose.yaml и выполните bash init-env.sh. Для полного автономного стенда с веб-интерфейсом используйте README.md. Далее описан отдельный запуск из IDE.
2. Установите JDK 21, Maven 3.9 и MySQL Server 8.4. Проверьте java -version и mvn -version в Git Bash. В MySQL Installer можно установить MySQL Workbench. Откройте локальное подключение администратора и в SQL Editor выполните команды ниже, подставив значение DB_PASSWORD из .env.

CREATE DATABASE forma CHARACTER SET utf8mb4;
CREATE USER 'forma'@'localhost' IDENTIFIED BY 'ВСТАВЬТЕ_ПАРОЛЬ_ИЗ_ENV';
GRANT ALL PRIVILEGES ON forma.* TO 'forma'@'localhost';

3. В IntelliJ IDEA выберите File → Open, укажите back/pom.xml, откройте как проект Maven. Если IDE спросит о доверии к каталогу, подтвердите для проверенной локальной копии. В Project Structure выберите установленный JDK 21. В Maven Tool Window нажмите Reload All Maven Projects.
4. Откройте ru.forma.App. В Run → Edit Configurations создайте Application. Main class — ru.forma.App, classpath — модуль forma. Working directory — каталог back. В Environment variables укажите значения из .env: DB_PASSWORD, INITIAL_PASSWORD и все BOOTSTRAP_*. Дополнительно задайте DEMO_DATA=true для примеров и COOKIE_SECURE=false только для отдельного HTTP-режима IDE с тестовыми данными. Для защищённого режима используйте Docker и HTTPS. Адрес MySQL по умолчанию jdbc:mysql://localhost:3306/forma. Если локальный драйвер сообщает Public Key Retrieval is not allowed, задайте для учебного подключения DB_URL=jdbc:mysql://127.0.0.1:3306/forma?allowPublicKeyRetrieval=true&sslMode=DISABLED. Используйте этот вариант только для своей локальной БД.
5. Нажмите Run. В журнале дождитесь Started App. GET http://localhost:8080/api/csrf возвращает имя заголовка и токен. Для запуска из Git Bash вместо IDE используйте из корня:

set -a
source .env
set +a
export COOKIE_SECURE=false # только HTTP-режим IDE
cd back
mvn test
mvn spring-boot:run

6. Тесты в src/test/java/ru/forma используют отдельную H2 в режиме MySQL. В IDEA запустите WorkflowTest зелёной кнопкой. Для сборки JAR выполните mvn package. После сборки можно запустить java -jar target/forma-1.0.0.jar с этими же переменными.
7. Подключение Postman. File → Import → выберите postman_collection.json из корня. Задайте password в переменных коллекции локально. baseUrl равен https://localhost:8443 для Docker (добавьте tls/ca.crt в доверенные CA Postman) или http://localhost:8080 для IDE. Откройте запросы по порядку. GET CSRF сохраняет маскированный токен. После успешного входа повторите GET CSRF для текущей сессии. Postman должен сохранять cookie JSESSIONID между запросами. Ответ «Портфель» содержит id доступных проектов. В переменной projectId укажите нужный id и откройте «Карточка». Выход выполняется POST-запросом с актуальным токеном.
8. Хранилище FILE_ROOT по умолчанию ./storage относительно рабочей папки. Приложению нужны права записи. Для переноса стенда сохраняйте БД и каталог документов вместе.
