# Tasarım token sözleşmesi (Faz 0)

Mürekkep ve Korb aynı tasarım dilini konuşsun diye adlar tek: önce **surface →
raised → line → ink → ink-2 → accent**, sonra durum renkleri. Mürekkep bunları
CSS değişkeni (`src/client/editorial.css`), Korb ise Compose sabiti olarak
(`ui/theme/MarketTokens.kt`) taşır. Yeni ekranlar hard-coded renk yazmaz.

## Renk

| Token (Mürekkep `--mk-*`) | Compose alanı | Rol |
|---|---|---|
| `--mk-surface` | `MarketPalette.surface` | Tuval |
| `--mk-raised` | `MarketPalette.surfaceRaised` | Kart / şerit zemini |
| `--mk-line` | `MarketPalette.line` | Saç teli ayırıcı |
| `--mk-ink` | `MarketPalette.ink` | Birincil metin |
| `--mk-ink-2` | `MarketPalette.ink2` | İkincil metin (miktar, tarih, fiyat) |
| `--mk-accent` | `MarketPalette.accent` | Tek vurgu; aksiyon ve seçim |
| `--mk-accent-soft` | `MarketPalette.accentSoft` | Seçili zemin |
| `--mk-ok` / `--mk-warn` / `--mk-danger` | `ok` / `warn` / `danger` | Durum |

Kural: aynı ekranda **tek vurgu** parlar. İkincil hiçbir öğe renklenmez; reyon
şeridi, miktar, fiyat `ink-2` ile sakinleşir.

## Ölçek

| Ölçek | Değerler |
|---|---|
| Yarıçap | 4 / 8 / 12 / 16 / 24 dp |
| Boşluk | 4 / 8 / 12 / 16 / 24 / 32 dp |
| Dokunma hedefi | en az 44 dp |
| MARKET satırı | 64 dp yükseklik, 48 dp görsel, 22 dp daire onay |

## Tipografi (iki ton)

- Birincil: 16 sp SemiBold (satır adı), 26 sp Bold (liste başlığı).
- İkincil: 12.5 sp Normal (miktar · fiyat), 10.5 sp Medium + 1 sp harf aralığı
  (kategori şeridi).

Mürekkep tarafında aynı ikili `--mk-ink` / `--mk-ink-2` ve 16 / 12.5 sp
ölçüsüyle uygulanır.
