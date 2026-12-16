# Repository Guidelines

## Project Structure

Burr is at the initial documentation stage. The root `README.md` introduces the project and `AGENTS.md` holds contributor guidance. Source, test, and asset directories have yet to be established. When adding the first implementation, update the README with its purpose, entry point, and the paths contributors will need.

## Development and Verification

The current checkout requires only Git to inspect and review. Build, local run, and test commands will depend on the first implementation. For documentation changes, run these commands from the repository root after staging the intended files.

- `git status --short` lists staged, unstaged, and untracked files so you can check the scope of the change.
- `git diff --cached` shows the exact patch proposed for commit, including newly staged files.
- `git diff --cached --check` checks the staged patch for whitespace errors.

## Style and Testing

Follow the README’s Markdown style with a single `#` title and LF line endings. Use descriptive headings and backticks for commands and paths. Preview edited Markdown and verify any links or command examples. When introducing code, document the chosen formatter, test file naming pattern, and test command alongside the setup steps.

## Commits and Pull Requests

The Git history begins with `first commit`. Use a short subject that names the change, such as `Document local setup`. In a pull request, explain what changed, why it matters, and how you verified it. Link a related issue when one exists.
