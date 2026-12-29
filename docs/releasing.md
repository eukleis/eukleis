# Releasing

Pushing a tag such as `v0.1.0` or `v0.1.0-alpha.1` starts the CD workflow. The tag must point to a commit on `main`. The workflow runs the CI jobs, publishes that version to Maven Central, waits until Maven Central has published it, and then creates the GitHub release. The version comes from the tag, not from `gradle.properties`. Maven Central does not let anyone delete or replace a released version.

## When the workflow fails

GitHub rejects a push that moves or deletes a `v*` tag. If the workflow fails before the upload and the fix needs a new commit, release the fix under the next version.

If the publish job fails after the upload, for example because the wait timed out, do not run it again: Maven Central rejects a second upload of the same version. Look up the deployment in the [Central Portal](https://central.sonatype.com/publishing/deployments). If Maven Central published it, create the GitHub release by hand:

```sh
gh release create v0.1.0 --verify-tag --generate-notes
```

Add `--prerelease` for an alpha, beta or rc version.

## Secrets

The workflow reads four secrets from a GitHub environment named `release`:

| Secret | Value |
|---|---|
| `MAVEN_CENTRAL_USERNAME` | User name of a Central Portal user token |
| `MAVEN_CENTRAL_PASSWORD` | Password of that user token |
| `SIGNING_KEY` | Output of `gpg --export-secret-keys --armor <key id>` |
| `SIGNING_KEY_PASSWORD` | Passphrase of the signing key |
