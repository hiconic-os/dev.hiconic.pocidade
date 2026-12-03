# RX image building blocks

The two local composite actions are adapted from the existing
`Proventem-Claims-Platform/proventem-pipeline` RX actions. They preserve modeled
configuration assembly and descriptor-only application identity. They have no
customer-specific names, runtime credentials or cluster dependencies.

Inputs enter shell commands via environment variables rather than expression
interpolation into shell source. `assemble-rx-application` produces the app and
resolved setup version; `publish-rx-image` builds, labels and pushes the image.
The caller workflows live in the same repository as `pocidade-prod-setup`.
