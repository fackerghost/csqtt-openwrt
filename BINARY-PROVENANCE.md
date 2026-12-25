# Происхождение клиентского ядра

Файл `package/csqtt-client/files/csqtt-client` — это OpenWrt-клиент CSQTT 2.5.3
для `aarch64_cortex-a53`, собранный из публичного исходника Afteroid.

- Источник: [Afteroid/csqttr](https://github.com/Afteroid/csqttr), каталог
  `rust-client`, коммит `cdea5ccda317a5c2398b89b135cd47719ecca81d`.
- Сборка: `build-csqtt-client.sh` (workflow
  `.github/workflows/build-csqtt-client.yml`), цель
  `aarch64-unknown-linux-musl`, статическая musl-сборка через
  `cargo-zigbuild`.
- Внутренний путь в пакете: `/usr/sbin/csqtt-client`.
- SHA-256 бинарника: `3403cbd1f63824ff1788713acd288f7d35c2fc1c60981a254f9e38bcd025d539`.
- Версия: CSQTT 2.5.3 (Afteroid, `VK Workspace` / `vk_workspace`).

В OpenWrt-интеграции прямой CLI вызывается с `--provider vk_workspace` для
режима VK Teams Workspace и с `--provider vk_calls` для старого режима VK Calls.
TUN-интерфейсом управляет отдельный helper `csqtt-tunfd` через abstract
Unix-socket (`--tun-uds csqtt-tun`), поэтому клиентский процесс работает без
root-привилегий.

Лицензия исходника — PolyForm Noncommercial 1.0.0 с обязательными
уведомлениями `Required Notice: Copyright 2026 amurcanov`. Тексты лицензий и
уведомлений сохранены в `LICENSE`, `NOTICE.md`, а также в
`package/csqtt-client/files/licenses/`.
