# Pocidade help and translations

The administration interface and its help support German, Brazilian Portuguese,
English, Russian, Italian, French, Slovak and Spanish. Everything ships with the
web application. No translation service or documentation server is needed.

## Authoring

`src/help/manifest.json` is the shared table of contents. Topic IDs and section
IDs are language independent and form the link contract for contextual help.
Each language has one Markdown file per topic in this directory. The revision
comment, section IDs and their ordering must agree with the manifest. When a
chapter changes, update all eight translations and increment its revision in
the manifest and Markdown headers together.

Use `## Localized heading {#stable-section}` for section headings and relative
links such as `[Credentials](proxy.md#credentials)` for cross references.
Only `http:` and `https:` external links are rendered. The viewer rewrites
internal links to the current workspace help tab, preserving the selected
language. Standard Markdown lists, code blocks and tables are supported.
Marked renders the Markdown in the browser; DOMPurify sanitizes its HTML.
One lazy asset chunk per language contains its thirteen chapters.

`npm run validate:content` checks all topics, revisions, section titles and IDs,
links, UI message coverage and placeholder parity. `npm run build` runs it
automatically. Browser tests cover all eight languages, draft and enum-value
preservation, routing, contextual F1, confidential dialogs and sanitization.

## Interface messages

`src/locales/languages.json` defines language names and formatting locales.
English source strings are the keys in `src/locales/messages.json`. Each value
contains translations in this fixed order:

1. German
2. Portuguese
3. Russian
4. Italian
5. French
6. Slovak
7. Spanish

Call `t("Message {0}", value)` in reactive JSX. Do not translate artifact
coordinates, role identifiers, user-entered names, regular expressions, scope
codes or wire-enum values. Translated `<option>` elements must have an explicit
canonical `value`. Server-provided Reason text is kept verbatim in technical
details; the interface translates the accompanying user-facing explanation.

Language selection first honors the initial route's `lang`, then the saved
browser preference, then supported browser languages, falling back to English.
A selection applies to UI and help immediately. It is stored as
`pocidade.language` and shared across browser tabs through the storage event.
Open workspaces and editor values stay mounted during a language change.

## Contextual help

Place `data-help="topic#section"` on the smallest meaningful input region.
`HelpButton` uses a Lucide CircleHelp icon and the same contextual navigation
as F1. A focused region takes precedence over the current route fallback.
Help normally opens a workspace tab; repeated opening reuses the same target.
With an open modal, help opens a separate browser tab so the modal and its
unsaved credentials remain untouched. Public help is available before sign-in;
it exposes documentation only, without repository data or administration links.

The help viewer has independently scrolling navigation and article panes, a
localized full-text topic search, an in-page outline, related-topic links and
browser Back/Forward support.

## Branding

The approved Bossa Nova wordmark is rendered by `src/Brand.tsx` in the sidebar,
sign-in card and public help header. The original transparent image and final
image-generation prompt are in `src/assets/brand/`.
