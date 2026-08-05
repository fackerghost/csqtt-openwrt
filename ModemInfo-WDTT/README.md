# ModemInfo

Красивый Android-дашборд для LTE/4G-модема на OpenWrt с 3ginfo-lite и MBIM. Приложение подключается к роутеру по SSH, показывает сигнал, диапазоны, температуру, трафик текущего месяца и выполняет безопасный набор команд управления.

## Что уже работает

- Jetpack Compose / Material 3 интерфейс с демонстрационным режимом.
- RSRP-график, RSRQ, SINR, качество сигнала, оператор и технология доступа.
- Активные LTE bands, температура и радиопараметры из 3ginfo-lite.
- RX/TX и общий месячный трафик с сохранением на OpenWrt.
- Включение, выключение и reset модема через фиксированные SSH-команды.
- TOFU-проверка SSH host key: fingerprint закрепляется после первого подключения.
- Пароль шифруется ключом из Android Keystore и не попадает в backup.
- Android-совместимый JSch без Bouncy Castle: разрешены только ECDH NIST P-256 и DH group14, поэтому системный BC provider и X25519 не используются.

## Подготовка OpenWrt без агента ModemInfo

Приложение выполняет штатные команды OpenWrt напрямую по SSH. Файл `/usr/libexec/modeminfo` больше не используется. Для данных модема нужны уже установленные `3ginfo-lite`, `sms_tool` и `jsonfilter`. Для месячной статистики установите vnStat 2:

```sh
opkg update
opkg install vnstat2
mkdir -p /etc/vnstat
sed -i 's#^[[:space:]]*DatabaseDir.*#DatabaseDir "/etc/vnstat"#' /etc/vnstat.conf
sed -i 's#^[[:space:]]*SaveInterval.*#SaveInterval 30#' /etc/vnstat.conf
/etc/init.d/vnstat enable
vnstat --add -i wwan0 2>/dev/null || true
/etc/init.d/vnstat restart
sleep 15
killall -HUP vnstatd
```

Проверьте обе команды, которые использует приложение:

```sh
sh /usr/share/3ginfo-lite/3ginfo.sh
vnstat -i wwan0 --json m 1
```

Если `month` сначала пуст, приложение временно показывает счётчики текущего подключения из 3ginfo. После первой записи vnStat источником автоматически становится его постоянная месячная база. Уже потраченный до установки vnStat трафик в базу задним числом не попадёт.

Интерфейс `wwan0` в приложении определяется динамически через секцию `3ginfo.@3ginfo[0].network`, поэтому вручную он зафиксирован только в команде первичной настройки vnStat. `DatabaseDir /etc/vnstat` сохраняет базу после перезагрузки, а `SaveInterval 30` уменьшает количество записей во flash. Для роутера с USB-накопителем лучше разместить базу vnStat на нём.

Для Thales MV31-W температура берётся из поля `mtemp`, которое 3ginfo-lite получает командой `AT^TEMP?`. В приложение не передаются IMEI, IMSI и ICCID из полного ответа 3ginfo.

## Сборка Android

Требуются Android Studio с JDK 17 и Android SDK 36. Откройте корень проекта, дождитесь Gradle Sync и запустите конфигурацию `app`. Проект использует AGP 8.13.2, Gradle 8.13 и Compose BOM 2026.04.01.

Первый запуск показывает демонстрационный экран. Нажмите шестерёнку, укажите IP, SSH-порт, пользователя и пароль OpenWrt. Первый успешный вход закрепит fingerprint ключа роутера.

## Следующие производственные шаги

- перейти с root/password на отдельного пользователя и SSH-ключ с ограниченным `authorized_keys command=`;
- добавить экран управления разрешёнными bands через vendor-команды Thales;
- хранить долгую историю сигнала в Room и добавить фоновые уведомления о деградации сети;
- добавить мастер автоматической проверки конфигурации vnStat.
