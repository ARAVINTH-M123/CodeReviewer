# PostgreSQL Database Design

This design supports automatic code reviews triggered by GitHub pushes and does not include authentication tables.

## ER Diagram

```text
repositories (PK: id)
  |--< reviews (PK: id, FK: repository_id -> repositories.id)
        |--< issues (PK: id, FK: review_id -> reviews.id)
        |--|| review_summaries (PK/FK: review_id -> reviews.id)
```

## Tables

### `repositories`
Stores GitHub repository metadata.

Key columns:

- `id` primary key
- `github_owner`
- `github_repository_name`
- `github_full_name` unique
- `github_html_url`
- `github_clone_url`
- `default_branch`
- `is_private`
- `is_active`

### `reviews`
Stores one review record for every GitHub push event.

Key columns:

- `id` primary key
- `repository_id` foreign key to `repositories.id`
- `github_delivery_id` unique id for the webhook delivery
- `commit_sha`
- `branch_name`
- `pusher_login`
- `triggered_at`
- `completed_at`
- `status`

### `issues`
Stores every issue detected during a review.

Key columns:

- `id` primary key
- `review_id` foreign key to `reviews.id`
- `file_path`
- `line_number`
- `column_number`
- `severity`
- `category`
- `rule_key`
- `title`
- `description`
- `recommendation`
- `code_snippet`
- `is_resolved`

### `review_summaries`
Stores the aggregate quality score and review statistics.

Key columns:

- `review_id` primary key and foreign key to `reviews.id`
- `quality_score`
- `total_files_scanned`
- `total_lines_scanned`
- `total_issues`
- `critical_issues`
- `high_issues`
- `medium_issues`
- `low_issues`
- `generated_at`

## Relationships

### `repositories` to `reviews`

- One repository can have many reviews.
- Each review belongs to exactly one repository.
- The foreign key is `reviews.repository_id`.
- This is a one-to-many relationship because a single GitHub repository can receive many pushes over time.

### `reviews` to `issues`

- One review can produce many issues.
- Each issue belongs to exactly one review.
- The foreign key is `issues.review_id`.
- This is a one-to-many relationship because a single push can surface multiple code problems across multiple files.

### `reviews` to `review_summaries`

- One review has exactly one summary row.
- Each summary belongs to exactly one review.
- The foreign key is `review_summaries.review_id`, which is also the primary key.
- This is a one-to-one relationship because there should be one aggregate result set per review execution.

## Normalization Notes

- Repository metadata is stored once and reused by many reviews.
- Review-specific data is kept separate from issue-level data.
- Summary statistics are kept in their own table to avoid repeating aggregate values across issue rows.
- The design avoids duplicated repository or summary data inside the issue table.

## JPA Mapping Summary

- `GitRepository` maps to `repositories`
- `Review` maps to `reviews`
- `Issue` maps to `issues`
- `ReviewSummary` maps to `review_summaries`
- Repositories extend `JpaRepository` and do not add business logic yet