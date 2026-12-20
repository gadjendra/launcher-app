# Void Home

Minimalist Android launcher in the style of Niagara.
Минималистичный лаунчер для Android в стиле Niagara.

## Features / Возможности

- The home screen shows only your pinned apps; the full list is behind the alphabet strip on the right.
- Bottom row: date, weather, settings and search.
- Customizable fonts, text effects, icon styles and indicators (battery, Wi-Fi, mobile network).
- English and Russian interface.
- Android 5.0 and newer (minSdk 21).

На главном экране только закреплённые приложения, весь список за алфавитной полосой справа. Внизу дата, погода, настройки и поиск. Настраиваются шрифты, эффекты текста, стили значков и индикаторов. Интерфейс на русском и английском.

## Privacy / Приватность

No ads, no analytics and no crash-reporting libraries. No accounts, and no device or user identifiers are sent anywhere.

The app uses the network only for the weather feature:
- Open-Meteo: current weather for the chosen coordinates, and city search by name (the text you type and the interface language are sent).
- Nominatim (OpenStreetMap): finds the city name from coordinates in automatic mode (coordinates and the interface language are sent). In automatic mode the Android system geocoder is asked first; depending on your device it may send the coordinates to the system provider (usually Google), which the app cannot control.

Permissions: internet; approximate location (optional, only for automatic weather); network, Wi-Fi and phone state (only for the status indicators). The donation button opens PayPal in your browser.

Без рекламы, без аналитики и без библиотек отчётов о сбоях. Нет учётных записей, никакие идентификаторы устройства или пользователя никуда не отправляются.

Сеть используется только для погоды:
- Open-Meteo: текущая погода по выбранным координатам и поиск города по названию (отправляются введённый текст и язык интерфейса).
- Nominatim (OpenStreetMap): определение названия города по координатам в автоматическом режиме (отправляются координаты и язык интерфейса). В автоматическом режиме сначала запрашивается системный геокодер Android; в зависимости от телефона он может передать координаты системному провайдеру (обычно Google), приложение на это не влияет.

Разрешения: интернет; приблизительное местоположение (необязательно, только для автоматической погоды); состояние сети, Wi-Fi и телефона (только для индикаторов). Кнопка пожертвования открывает PayPal в браузере.

## License / Лицензия

Copyright (C) 2026 gadjendra

This program is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License version 3 as published by the Free Software Foundation. See the `LICENSE` file. Fonts are distributed under the SIL Open Font License 1.1, see `app/src/main/assets/FONT_LICENSES.txt`.

Программа распространяется по лицензии GNU GPL версии 3 (файл `LICENSE`). Шрифты распространяются по SIL Open Font License 1.1 (файл `app/src/main/assets/FONT_LICENSES.txt`).
