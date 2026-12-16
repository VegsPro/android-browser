# Browser+ — современный Android-браузер

Полноценный мобильный браузер на **Jetpack Compose + Material 3** с уникальной функцией **интерактивного HTML-редактора** (аналог Inspect Element / Edit as HTML в Chrome DevTools).

## Возможности

### Основной браузер
- Множественные вкладки + приватный режим (инкогнито)
- Адресная строка с индикатором безопасности
- История посещений (Room)
- Закладки
- Стартовая страница с часто посещаемыми сайтами
- Выбор поисковой системы (Google / DuckDuckGo / Яндекс / Bing)
- Блокировщик рекламы (локальный hosts-список)
- Do Not Track
- Тёмная тема + AMOLED pure black + динамические цвета Material You
- Pull-to-refresh (через WebView)

### HTML-редактор (ключевая фича)
- Режим редактирования страницы (`contentEditable`)
- Инспектор элементов (long-press / Ctrl+click)
- Редактор HTML / CSS / JS с живым применением
- Консоль выполнения JS
- Экспорт `outerHTML`
- История правок (undo/redo в JS)

## Технологии

| Компонент | Стек |
|-----------|------|
| UI | Jetpack Compose, Material 3 |
| Web | Android WebView + androidx.webkit |
| Архитектура | MVVM + Clean, Hilt |
| БД | Room |
| Асинхронность | Coroutines + Flow |
| Сеть | OkHttp (для будущего) |
| minSdk / targetSdk | 26 / 34 |

## Сборка

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Требуется JDK 17+.

## Установка

1. Скачайте APK из [Releases](../../releases)
2. Разрешите установку из неизвестных источников
3. Установите и откройте

## Структура

```
app/src/main/java/com/example/browser/
├── ui/           # Compose-экраны и компоненты
├── web/          # WebView + JS-мост редактора
├── data/         # Room, репозитории
├── domain/       
├── di/           # Hilt
└── utils/
```

## Ограничения v0.1.0

- Загрузки, автозаполнение паролей, Reader Mode, голосовой поиск — каркас (в следующих версиях)
- Синтаксическая подсветка редактора — monospace (CodeMirror можно добавить через WebView)
- Группировка вкладок — базовая
- Сессионное восстановление вкладок — через Room (частично)

## Лицензия

MIT
