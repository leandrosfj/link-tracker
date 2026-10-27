CREATE TABLE workspaces (
 id uuid PRIMARY KEY,
 name varchar(120) NOT NULL,
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE users (
 id uuid PRIMARY KEY,
 workspace_id uuid NOT NULL REFERENCES workspaces(id),
 email varchar(254) NOT NULL UNIQUE,
 password_hash varchar(100) NOT NULL,
 role varchar(20) NOT NULL CHECK (role = 'ADMIN'),
 created_at timestamptz NOT NULL DEFAULT now()
);
CREATE TABLE links (
 id uuid PRIMARY KEY,
 workspace_id uuid NOT NULL REFERENCES workspaces(id),
 code varchar(8) NOT NULL UNIQUE CHECK (code ~ '^[A-Za-z0-9]{8}$'),
 name varchar(120) NOT NULL,
 destination_url varchar(4096) NOT NULL,
 utm_source varchar(100) NOT NULL,
 utm_medium varchar(100) NOT NULL,
 utm_campaign varchar(100) NOT NULL,
 active boolean NOT NULL DEFAULT true,
 expires_at timestamptz,
 created_at timestamptz NOT NULL DEFAULT now(),
 updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX links_workspace_created_idx ON links(workspace_id, created_at DESC, id);
CREATE TABLE click_events (
 event_id uuid PRIMARY KEY,
 link_id uuid NOT NULL REFERENCES links(id),
 occurred_at timestamptz NOT NULL
);
CREATE INDEX click_events_link_time_idx ON click_events(link_id, occurred_at);
CREATE TABLE audit_log (
 id uuid PRIMARY KEY,
 actor_id uuid NOT NULL REFERENCES users(id),
 link_id uuid NOT NULL REFERENCES links(id),
 action varchar(30) NOT NULL CHECK (action IN ('link.created','link.deactivated')),
 occurred_at timestamptz NOT NULL DEFAULT now()
);
