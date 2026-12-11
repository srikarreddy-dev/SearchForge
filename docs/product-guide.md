# SearchForge — product guide and edition specification

**Public engineering preview; no paid edition is available.** Product focus: Offline search relevance assessment. Existing core and merged preview are implemented; other tier descriptions are proposed requirements. Public visibility does not grant a license.

## Setup and first workflow

Java 17+. Compile and run the README tests using javac with strict warnings.

Call `io.searchforge.RunComparison.compare(baseline, candidate, judgments, k, maxDrop)`. Inputs are maps from query ID to ordered result IDs, and query ID to graded document judgments. Query sets must match and judgments must be nonempty. The result is sorted by query ID and contains baseline/candidate nDCG and a per-query gate. A failed gate indicates a drop beyond the supplied tolerance.

## Verification and troubleshooting

- Run README verification commands on the checked-out revision, where permitted.
- [Post-merge CI evidence](https://github.com/srikarreddy-dev/SearchForge/actions/runs/48640343687) is historical, not a warranty.
- Use synthetic inputs. Report revision, environment, configuration and sanitized errors; never submit secrets.
- Do not infer safety or correctness from a missing finding or failed report.

## Edition specification

| Edition | Scope | Release requirement |
|---|---|---|
| Community | Existing documented core | Publicly viewable; reuse rights not established |
| Pro | Per-query and aggregate nDCG regression gates; dataset import/export and reproducible latency tests | Preview implemented; remaining features require documented API, positive and negative tests, clean-install verification and versioned outputs |
| Team | Shared judgment collections, baseline registry and scoped review workflows | Planned; demonstrate scope isolation, authorized collaboration, configuration history and conflict handling |
| Enterprise | Authenticated service boundary, data retention, independent real-world relevance validation and operational security | Planned; threat model, least privilege, recovery/retention tests, independent review and support terms |
| Commercial/OEM | Support, integration and separately negotiated add-ons | Not offered; ownership, dependency and written agreement review required |

## Security and operational boundaries

Single-process in-memory index, not distributed search; synthetic judgments do not establish real-world quality. No service-level agreement, hosted service or compliance certification is promised.

## Licensing and distribution

No LICENSE file is currently present and the README does not declare reuse rights. Public visibility is not permission to copy, redistribute or commercialize the source. Before distributing any edition, the maintainer must verify ownership, dependency obligations and any contributor rights and choose and publish appropriate terms. The planned model is a permissively licensed core where authorized, paid support or services and separately developed add-ons under reviewed terms. This guide grants no additional rights, and sets no pricing or entitlement system.

## Release checklist

- [ ] Resolve and publish approved license and notices before distribution.
- [ ] Complete remaining Pro functionality with end-to-end tests.
- [ ] Complete Team and Enterprise isolation, governance and audit controls.
- [ ] Publish versioned artifacts, user/administrator guides and upgrade/rollback notes.
- [ ] Independently review release and document support/security contact arrangements.

## Aggregate relevance report preview

Use `RunComparison.summarize(baseline, candidate, judgments, k, maxQueryDrop, maxMeanDrop)` for macro-mean nDCG before and after, query count, count of per-query threshold violations, per-query rows and a combined pass result. A mean improvement cannot hide a query-level threshold violation. Both tolerances are finite absolute nDCG drops in [0,1]. The caller supplies equivalent runs and judgments; this is not independent relevance certification.

## Versioned review profile (local collaboration preview)

Use `RunComparison.review(baseline, candidate, judgments, new RunComparison.Profile(1, "search", 2, 10, 0.05, 0.02))`. The report retains the typed profile and aggregate/per-query results. Invalid revisions and thresholds fail. Keep the profile and judgment dataset in a trusted source revision; it is not a hosted dataset registry or authenticated review.

## Audit evidence preview

Call `RunComparison.evidence(baseline, candidate, judgments, profile)`. The input digest binds sorted query and judgment keys, grades, ordered rankings and profile settings. It does not authenticate the judgments or independently verify the returned report; retain trusted inputs and digest. Length-prefixed UTF-8 fields are hashed; retain the digest independently. Not signed or immutable logging.

## Release source inventory

Run `python3 tools/release_inventory.py > /tmp/source-inventory.json` from a clean repository root and `python3 tools/release_inventory.py --verify /tmp/source-inventory.json` against the same revision. CI tests the inventory tool and archives a bounded, deterministic manifest of tracked regular files, Git blob IDs and SHA-256 hashes of checkout bytes. Dirty tracked files and unsupported file types fail closed; untracked files are intentionally excluded. This requires a trusted checkout with no concurrent writer, and line-ending conversion can change hashes. It is a source inventory, not a dependency SBOM, signed provenance, reproducible binary build or security certification. Retain the manifest independently.
