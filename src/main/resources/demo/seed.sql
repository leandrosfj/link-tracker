-- Fictional portfolio fixtures. Event dates are anchored on first initialization.
INSERT INTO links(id,workspace_id,code,name,destination_url,utm_source,utm_medium,utm_campaign,active,created_at)
VALUES
 ('33333333-3333-4333-8333-333333333331','11111111-1111-4111-8111-111111111111','Launch01','Autumn collection','https://example.com/products','newsletter','email','autumn-collection',true,now()-interval '3 days'),
 ('33333333-3333-4333-8333-333333333332','11111111-1111-4111-8111-111111111111','Course01','Creator workshop','https://example.com/workshop','instagram','social','creator-workshop',true,now()-interval '4 days'),
 ('33333333-3333-4333-8333-333333333333','11111111-1111-4111-8111-111111111111','Weekly01','Weekend newsletter','https://example.com/newsletter','newsletter','email','weekend-reading',false,now()-interval '5 days')
ON CONFLICT(id) DO NOTHING;

INSERT INTO click_events(event_id,link_id,occurred_at)
SELECT md5(l.id::text || ':' || d::text || ':' || n::text)::uuid,
       l.id,
       (((now() AT TIME ZONE 'UTC')::date - 6 + d)::timestamp AT TIME ZONE 'UTC') + interval '10 hours' + n * interval '1 minute'
FROM links l CROSS JOIN generate_series(0,6) d
CROSS JOIN LATERAL generate_series(1, CASE l.code WHEN 'Launch01' THEN (ARRAY[9,14,7,19,13,24,18])[d+1] WHEN 'Course01' THEN (ARRAY[3,7,5,12,8,16,11])[d+1] ELSE (ARRAY[6,5,8,4,3,2,0])[d+1] END) n
WHERE l.id IN ('33333333-3333-4333-8333-333333333331','33333333-3333-4333-8333-333333333332','33333333-3333-4333-8333-333333333333')
ON CONFLICT(event_id) DO NOTHING;
