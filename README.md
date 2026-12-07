# TourneeGo – II dalies prototipas (Single Elimination)

Console prototype of the tournament bracket module from the design document `1-PSP.pdf`
(section 3, the version on the `dev` branch: rules 1–5, tests T1–T6, 6-team example A–F).

## Tools and versions
- JDK 25 (Gradle runs on it and uses it as the Kotlin toolchain)
- Kotlin 2.5.0 (Gradle plugin `kotlin("jvm")`)
- Gradle 9.9.3 through the wrapper (`gradlew` / `gradlew.bat`), Kotlin DSL
- JUnit 5.14.5 (tests only). No other libraries.

## Commands
```
./gradlew run     # starts the console menu
./gradlew test    # runs T1–T6 + seeding, lock rule and isolation tests
```

On Windows, use CMD (Command Prompt), not PowerShell. Switch the console to UTF-8 first, otherwise Lithuanian letters are garbled:
```
chcp 65001
gradlew.bat run
```

## Files
| File | What it does |
|---|---|
| `src/main/kotlin/Models.kt` | Data: `OrgId`, `Team`, `Match` (M number, round, k, `version` from 1), `Tournament`, `TournamentError` |
| `src/main/kotlin/BracketGenerator.kt` | Rules 1–3: bracket size, byes, standard seeding, winner of match k goes to ⌈k/2⌉ |
| `src/main/kotlin/ResultService.kt` | Rules 4–5: create tournament, save result (empty = 0, no negatives or draws, version check, lock) |
| `src/main/kotlin/TournamentRepository.kt` | Interface and in-memory storage keyed by `OrgId` |
| `src/main/kotlin/Main.kt` | Lithuanian numbered menu: reads input, calls the service, prints. No rules |
| `src/test/kotlin/TournamentTest.kt` | JUnit tests |

## Tests (document section 3, example A–F)
| Test | Checks |
|---|---|
| T1 | The bracket is exactly the document table: M1 A–bye, M2 D–E, M3 C–F, M4 B–bye, M5 A–?, M6 ?–B, M7 final |
| T2 | M2: D `3`, E empty → 3:0, D wins, M5 becomes A–D |
| T3 | M3: 2:2 → "Šiame formate rezultatas negali būti lygus", the top of M6 stays empty |
| T4 | M3 version 1: Admin1 2:1 is saved (version 2, C goes to M6); Admin2 0:2 → "Rezultatas jau pakeistas. Dabartinis rezultatas: 2:1" |
| T5 | M2: −1:−1 → "Rezultatas negali būti neigiamas", nothing saved |
| T6 | 1 or 17 teams → "Komandų turi būti nuo 2 iki 16" |
| Rule 5 lock | A result can be corrected until the winner's next match has a result |
| Isolation | Org B cannot read or save org A's tournament, and the repository refuses to store A's tournament under B |

## Demo steps (`./gradlew run`)
1. `3` creates "Kauno TF2 turnyras" with A–F for Organizacija A and prints the T1 bracket.
2. `5`, match `3`, scores `2` / `2` → draw error (T3).
3. `5`, match `2`, scores `-1` / `-1` → negative error (T5).
4. `5`, match `2`, scores `3` / empty → 3:0, D moves into M5 (T2).
5. `6`, match `3`: Admin1 `2` / `1`, Admin2 `0` / `2` → Admin1 saved, Admin2 gets "Rezultatas jau pakeistas" (T4).
6. `5` with M5 `2`/`0`, M6 `1`/`2`, M7 `3`/`1`, then `4`: "TURNYRO LAIMĖTOJAS: A" (document section 7).
7. `1` switches to Organizacija B, then `4` → "turnyras nerastas": B cannot see A's tournament.
8. `0` exits.

## Notes
- Rule 6 (only the creator and admins may edit) is shown here as two organizations: each one can only reach its own tournament.
- Rule 7 (refresh within 5 s) does not apply to a console prototype.
- Data is kept in memory only (no Cloudflare D1). There is one tournament per organization; creating a new one replaces the old one.
