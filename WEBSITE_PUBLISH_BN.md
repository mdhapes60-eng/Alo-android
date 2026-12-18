# ALO V9 — Free Website Publishing

ALO V9 publishes a generated static website to a per-project path in the public ALO repository's GitHub Pages site.

## One-time requirements
- The ALO GitHub repository must remain public for free GitHub Pages on the free plan.
- Add a GitHub Personal Access Token in ALO Settings.
- The token must have repository Contents read/write and Pages read/write permissions for `mdhapes60-eng/Alo-android`.
- A generated website must contain a valid root `index.html`.

## What Publish does
1. Runs ALO Quality Inspector checks for page content, mobile viewport and button-handler evidence.
2. If checks fail, asks the AI repair agent to fix the reported source issues and re-tests once.
3. Uploads website assets into the `gh-pages` branch under `sites/<project-id>/`.
4. Enables GitHub Pages on the repository if the token has permission.
5. Checks the latest Pages build and displays the free URL.

The resulting URL follows this pattern:

`https://mdhapes60-eng.github.io/Alo-android/sites/<project-id>/`

This is a free GitHub Pages subdomain/path, not a free custom domain. GitHub may take time to finish publishing. A successful source upload is not reported as a completed deployment until Pages reports a built status; otherwise the app labels it as deploying.

## Limits and honest failure handling
- Static HTML/CSS/JS sites are supported; server-side databases, PHP, Node servers and private backend services are not hosted by GitHub Pages.
- GitHub Pages usage, repository visibility and account limits apply.
- If the token lacks Pages permission, ALO reports the GitHub API error rather than claiming the site is live.
