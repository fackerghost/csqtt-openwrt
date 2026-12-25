# Происхождение клиентского ядра

Файл `package/csqtt-client/files/csqtt-client` — это OpenWrt-патченное ядро
CSQTT 2.5.3 для `aarch64_cortex-a53`.

- Источник: `starkugz/csqtt-openwrt`, релиз `v2.5.3-panel-3.0`,
  пакет `csqtt-core-2.5.3-openwrt-24.10.8-mediatek-filogic-aarch64_cortex-a53.ipk`.
- Внутренний путь в пакете: `/usr/bin/csqtt-2.5.3`.
- SHA-256 бинарника: `6f302155c9e1a2e66d0d5a3ab79a5e9f54f6628a63451287e15f720f0af190a7`.
- Версия ядра: `csqtt 2.5.3`.

Используется сборка из 24.10-пакета: в 25.12-пакете то же ядро переведено на
новый daemon/UCI-режим (`csqtt run`), а прямой CLI с `--turn-source vk_teams`
там отключён. Текущая интеграция OpenWrt в этом репозитории использует прямой
CLI и совместимый TUN-UDS, поэтому для неё нужен 24.10-бинарник. Серверный
протокол тот же — CSQTT 2.5.3.

Ядро получено из [Afteroid/csqttr](https://github.com/Afteroid/csqttr) и
OpenWrt-патчей [starkugz/csqtt-openwrt](https://github.com/starkugz/csqtt-openwrt).
Лицензия и обязательные уведомления — `LICENSE` и `NOTICE.md` в корне репозитория
и в `package/csqtt-client/files/licenses/`.
