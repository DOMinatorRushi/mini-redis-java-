Day 1 (Dec 2): Server receives PING bytes. Next: parse RESP.
Day 2 (Dec 3): Parser turns RESP into command lists. Next: reply with PONG.
Day 3 (Dec 4): Server replies to PING and ECHO. Next: GET/SET store.
Day 4 (Dec 5): NIO Selector handles many clients with one thread. Next: dispatcher and tests.
Day 5 (Dec 6): Dispatcher map, Maven project, 19 unit tests. Next: README and cleanup.
Days 7-11: Store, SET/GET/DEL/EXISTS, NX/XX, EX/PX, TTL, active expiry sweeper, 42 tests. Next: lists, hashes, sets, INCR.
Day 12 (Dec 8): INCR/DECR/INCRBY/DECRBY, APPEND, STRLEN, TYPE, store holds any type, WRONGTYPE error. Next: lists.
Day 13: lists with LPUSH/RPUSH/LRANGE/LPOP/RPOP/LLEN/LINDEX, array replies, empty lists vanish. Next: hashes.
Days 14-18: hashes, sets, KEYS/RENAME, snapshot persistence, WRONGTYPE matrix test.
