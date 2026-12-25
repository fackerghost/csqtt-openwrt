<p align="center">
  <img src="docs/csqtt-wordmark.svg" width="620" alt="CSQTT">
</p>

<p align="center">
  <strong>TURN-туннель для OpenWrt с красивым управлением через LuCI</strong><br>
  Интернет через CSQTT, маршрутизация Podkop, индикация и восстановление модема — в одном комплекте.
</p>

<p align="center">
  <a href="https://github.com/fackerghost/csqtt-openwrt/releases/latest"><img src="https://img.shields.io/badge/release-v1.3.0-4fd1ff?style=flat-square" alt="Последний релиз"></a>
  <img src="https://img.shields.io/badge/OpenWrt-25.12.x-00b5e2?style=flat-square" alt="OpenWrt 25.12.x">
  <img src="https://img.shields.io/badge/device-Huasifei_WH3000_Pro-8b7cff?style=flat-square" alt="Huasifei WH3000 Pro">
  <img src="https://img.shields.io/badge/arch-aarch64__cortex--a53-42e6a4?style=flat-square" alt="aarch64_cortex-a53">
</p>

## Что это

CSQTT превращает TURN-соединение в полноценный сетевой туннель на роутере. Клиент работает без отдельного приложения на телефоне: устройства подключаются к обычному Wi-Fi, а управление, импорт ссылки и диагностика доступны прямо в LuCI.

Актуальная сборка предназначена для **Huasifei WH3000 Pro**, **OpenWrt 25.12.x** и архитектуры **aarch64_cortex-a53**.

## Возможности

- импорт готовой ссылки `csqtt://` без ручного заполнения параметров;
- **VK Workspace / VK Teams** — гостевые TURN-креды без VK-аккаунта и VK-хешей;
- режим **VK Calls** с ручными хешами оставлен для совместимости;
- нативный интерфейс `csqtt_tun` и отображение состояния подключения;
- задержка TURN, время работы, активные воркеры и счётчики трафика;
- полный маршрут домашней сети через CSQTT или выборочная маршрутизация через Podkop;
- автоматический возврат Podkop в Proxy после отключения туннеля;
- защита служебного трафика CSQTT от зацикливания через собственный туннель;
- управление физической кнопкой и штатным двухцветным LED Huasifei;
- безопасный сброс данных сервера перед импортом новой конфигурации;
- отдельная утилита восстановления мобильного модема с подробным журналом в LuCI.

## Установка

Скачайте из [последнего релиза](https://github.com/fackerghost/csqtt-openwrt/releases/latest) три пакета:

- `csqtt-client-2.5.3-r2.apk` — клиент 2.5.3 и системные службы;
- `luci-app-csqtt-1.0-r26.apk` — интерфейс управления LuCI;
- `luci-app-modem-recovery-1.0-r19.apk` — восстановление мобильного модема.

Передайте их в `/tmp` роутера и установите:

```sh
apk add --allow-untrusted \
  /tmp/csqtt-client-2.5.3-r2.apk \
  /tmp/luci-app-csqtt-1.0-r26.apk \
  /tmp/luci-app-modem-recovery-1.0-r19.apk
```

После установки откройте **LuCI → Службы → CSQTT → Импорт**, вставьте ссылку `csqtt://` со своего сервера и запустите подключение на главной странице.

## VK Workspace

В настройках CSQTT выберите **Источник TURN → VK Workspace / VK Teams**. В этом
режиме клиент сам создаёт гостевую комнату VK Teams и получает TURN-креды:
VK-аккаунт, хеши и ручная ссылка на звонок не нужны.

Прежний режим **VK Calls** с ручными хешами оставлен в списке для совместимости,
но после отключения анонимных звонков VK он требует авторизованных хешей и
пользовательского VK-аккаунта. Для обычного подключения используйте VK Workspace.

## Режимы маршрутизации

| Режим | Как работает |
|---|---|
| **Интеграция с Podkop включена** | Podkop использует `csqtt_tun` как VPN-интерфейс и направляет через него выбранные домены, IP и подсети. |
| **Интеграция с Podkop выключена** | Весь IPv4-трафик LAN идёт через CSQTT; существующие интерфейсы WireGuard не изменяются. |
| **CSQTT остановлен** | Созданные клиентом правила удаляются, а Podkop возвращается в режим Proxy. |

## Индикация Huasifei

| Цвет | Состояние |
|---|---|
| Синий горит | Интернет доступен, Podkop работает в Proxy |
| Синий мигает | CSQTT запускается или ожидает туннель |
| Фиолетовый | CSQTT и туннель работают |
| Красный мигает | Ошибка подключения или восстановление модема |
| Красный горит | Модем не обнаружен или пакеты не проходят |

Индикацию и действие физической кнопки можно отключить в настройках CSQTT.

## Восстановление модема

Раздел **Службы → Восстановление модема** проверяет реальное наличие интернета, показывает ход восстановления и ведёт журнал прямо в браузере. Поддерживаются конфигурации с ModemManager и `luci-app-5gmodem`; DNS роутера пакет не меняет.

## Происхождение проекта

Клиентское ядро 2.5.3 собирается из [Afteroid/csqttr](https://github.com/Afteroid/csqttr);
OpenWrt-обвязка и TUN-helper развиты на основе
[starkugz/csqtt-openwrt](https://github.com/starkugz/csqtt-openwrt) и этого
репозитория.
исходный проект — [amurcanov/csqtt](https://github.com/amurcanov/csqtt). Пакет и
интеграция для OpenWrt/Huasifei WH3000 Pro развиваются в этом репозитории.

Лицензия и обязательные уведомления: [LICENSE](LICENSE), [NOTICE.md](NOTICE.md).
В пакете устанавливаются также лицензии Gooby под `/usr/share/licenses/csqtt-client/`.

## Сборка

Клиентское ядро собирается из Afteroid скриптом `build-csqtt-client.sh`
(нужны Rust, Zig и `cargo-zigbuild`), затем пакеты для OpenWrt 25.12.5
собираются скриптом `build-openwrt-csqtt.sh`:

```sh
./build-csqtt-client.sh
./build-openwrt-csqtt.sh
```

Или вручную через GitHub Actions: **Actions → Build Afteroid CSQTT client**,
затем **Actions → Build CSQTT OpenWrt packages**.

WDTT признан устаревшим и больше не входит в актуальный комплект. Предыдущие выпуски сохранены в архиве релизов.

---

<p align="center">
  Разработчик: <strong>Jordan_Dias</strong> · <a href="https://t.me/Jordan_Dias">Telegram разработчика</a>
</p>
