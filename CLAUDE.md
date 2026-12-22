# CLAUDE.md

Hygamble: a client-side Fabric mod that turns rare drops on Hypixel SkyBlock into case openings, for
players who want more excitement from their drops.

Keep this file short: it is loaded into every session and costs tokens every time. It holds
rules and pointers only. Current state goes in `docs/STATUS.md`, ideas and decisions in
`docs/PROJECT_PLAN.md`, the file-by-file code map in `docs/ARCHITECTURE.md`.

## Start of every session

1. Load the `cost-saver:cost-saver` skill before the first tool call. If it isn't in the skill
   list, tell the owner in one line and carry on.
2. Be on an up-to-date `dev`. The hook `.claude/hooks/sync-dev.sh` does this; if it prints a
   `SYNC-DEV` line, act on it or tell the owner.
3. Read `docs/STATUS.md`. Open the other docs only when the task needs them.

## Branches and pull requests

- **`dev` is where all work happens. `main` holds only released, working code.** Commit and push
  to `dev` freely after each finished change.
- **This is the owner's explicit permission to push to `dev`,** also when a cloud session names
  its own `claude/...` or `ccr-...` branch. Don't push those session branches.
- **Never commit or push to `main`.** It changes only through a pull request from `dev`.
- **Open a pull request only when the owner asks** ("pull it", "merge to main", "open a PR").
  You may ask whether they want one when work looks ready.
- **Never merge it yourself.** "Merge it" means: open it, wait for the checks, report the result.
  The owner presses merge.
- After the owner has merged, fast-forward `dev`: `git merge --ff-only origin/main`, then push. If
  that fails because `main` has changes `dev` lacks, stop and ask.
- Never force-push, reset or rebase `dev` or `main`. `dev` being ahead of `main` is normal.
- Commit messages: a short imperative subject, then why.

## Working with the owner

- Explain things in plain words. Normal technical terms are fine (branch, API, cache, database,
  log). Avoid deep programming jargon, or explain it in a few words.
- Keep answers short: the result, question or next step first, then a few bullets at most.
- Give one recommendation, not a list of options. Technical choices are yours.
- **Ask first** before: pull requests, releases, test builds, changes to GitHub settings or
  workflows, deleting data, and changing a default that existing users already have.
- If the project needs something the cloud environment lacks (a blocked website, a variable, a key,
  a system tool), propose the change with the environment tools: a new environment named after this
  repository, or an update if it already has its own. Never fake the missing part.
- Say plainly what you could not test, and give the owner the steps to check it.
- Write ideas the owner mentions into `docs/PROJECT_PLAN.md` right away. Write decisions there
  too, with the reason, so they aren't reopened.

## Rules for the code

- **Only watch and draw.** Never send anything to the server, click in a menu or act for the player.
- **Never lose or change a drop.** The result is always the one the server sent. Every message that is
  held back is shown again, also after an error, a skip or a disconnect.
- **Nothing may give a result away** before its animation is over: chat, sounds, tooltips, history.
- **Play money only.** No real money, no in-game coins, no bets between players.
- Animations never cost the game its frame rate: scenes are drawn on the background thread.
- `core` and `pixel` stay free of Minecraft classes, so they can be tested without the game.
- Never commit secrets, personal data, real user files or temporary debug helpers.
- No telemetry or analytics.
- Keep saved data working: never rename a stored key, id or setting without a migration and a
  test for it.
- Catch errors where they can be handled and show a message a non-technical user understands.
  Never swallow an error silently.
- Every setting gets a clear name that says what it does, and a short description.
- Shared code lives in one place: look for an existing helper before writing one. Split files
  that grow past about 400 lines.

## Before every commit

- Tests and lint pass. New features and bug fixes come with a test. Never skip or weaken a test
  to get a pass.
- For a visual change, look at the screenshots of the in-game test.
- `CHANGELOG.md` → **Unreleased** has a line for every change a user notices, in plain words.
- The README matches the new behaviour.

## Commands

Needs JDK 25. Gradle downloads everything else.

Build and unit tests:

```bash
./gradlew build
```

Play through the mod in a real client (about 2 minutes; screenshots go to
`build/run/clientGameTest/screenshots`):

```bash
xvfb-run -a -s "-screen 0 1280x800x24" ./gradlew runClientGameTest
```

## Plugin and mod rules

- **The host's rules come first** (Hypixel's rules on allowed modifications). If it is
  unclear whether something is allowed, leave it out or keep it off by default, and ask.
- **Stable for ever:** plugin id, command ids, view ids, config keys and saved-data shape. Users'
  hotkeys and settings depend on them. A test checks the list.
- **Existing users keep their settings.** A new default applies to new installs only. Each change
  to saved data gets a numbered migration step with a test.
- Undocumented parts of the host go in a table in `docs/ARCHITECTURE.md`: what, where, and the
  fallback. Check that table first when a host update breaks something.
- Prefix every resource name with the mod id.
- The supported Minecraft version is written in `gradle.properties` only.
- Minecraft runs in a cloud session, Hypixel doesn't. The in-game test imitates its messages and
  menus. Give the owner a short list to try on the real server.
- After several new settings, ask the owner whether the settings page needs tidying.

## Releasing (only when the owner asks)

1. Before a pull request into `main`, check whether users would notice the changes. If yes, ask
   the owner whether to release, so version and notes go into the same pull request.
2. On `dev`: raise the version (patch for fixes and small features, minor for bigger ones). In
   `CHANGELOG.md`, turn **Unreleased** into `## [<version>] - <date>` and add a new empty one.
3. Open the pull request when the owner says so. It lists what is new and what was not tested.
4. The owner merges, then starts **Actions → Release → Run workflow** on `main`. Cloud sessions
   can't push tags or create releases. Check afterwards that the release exists.

- Releases are built by GitHub from `main`, never from a local file. The Release workflow stays
  manual.
- Bug fixes are collected on `dev` and released together, not one by one.
- Make a test build only when the owner asks: start "Build and test" by hand on `dev`. The run then
  offers the jar for 5 days. Give the owner the link to the run.
- Keep to two workflows, "Build and test" and "Release". Shared steps go in `.github/actions/`.
  Every job has a `timeout-minutes`.

## Public repository

Anyone can read every file, commit, pull request, issue, release and build log, old versions
included. Deleting something later doesn't remove it from the history.

- Never write there: the owner's real name, email, location, employer, devices, accounts, plan or
  conversations, or anyone else's personal data.
- Write notes as facts about the project, not about the owner: "not tested with Office", not
  "the owner's work PC has no Office".
- Commits use a GitHub noreply address. The only attribution line is
  `Co-Authored-By: Claude <noreply@anthropic.com>`: no session links and no model names in
  commits or pull requests.
- Samples are made up. Remove metadata from images and sounds before adding them.
- Tell the owner private things in the chat only. If something private got in, stop and tell the
  owner before pushing.
- Security problems go through GitHub's private vulnerability reporting, not public issues.

## End of a session

Update `docs/STATUS.md`: what is in progress, what is untested, what comes next. Replace old
text instead of adding to it.
