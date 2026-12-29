# Contributing

For the validation projects: commons, notNull, notBlank, notEmpty.

## Build

Needs JDK 25.

```
mvn install
```

runs the tests too. A change in behaviour comes with a test.

## Commit messages

The messages decide the next version, so they follow
[Conventional Commits](https://www.conventionalcommits.org):

| message | version (from 0.2.0) |
|---|---|
| `fix: ...` | patch, 0.2.1 |
| `feat: ...` | minor, 0.3.0 |
| `feat!: ...`, or a `BREAKING CHANGE:` footer | minor while on 0.x, 0.3.0 (`.releaserc`) |
| `chore:`, `docs:`, `build:`, `test:` | no release |

## Release

For maintainers. semantic-release works out the next version from the commits on
`main` since the last tag. To release it, either

- put `[release]` in the message of the last commit you push, or
- start the manual `mvn-release` job in the pipeline of `main`.

The job sets the version in the poms, commits, tags, and moves `main` to the
next snapshot. The tag's pipeline then publishes the jars and creates the GitLab
release. With nothing to release since the last tag, the job does nothing.

Don't create the tag by hand: the poms would still have the snapshot version,
and no release would be published.

Release commons before a validator that needs the change: the release job
refuses `-SNAPSHOT` dependencies.

CI variables needed: `GITLAB_TOKEN`, `GIT_USER_NAME`, `GIT_PASSWORD`.
