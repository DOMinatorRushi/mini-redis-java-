Day 1 (Dec 2): Server receives PING bytes. Next: parse RESP.
Day 2 (Dec 3): Parser turns RESP into command lists. Next: reply with PONG.
Day 3 (Dec 4): Server replies to PING and ECHO. Next: GET/SET store.
Day 4 (Dec 5): NIO Selector handles many clients with one thread. Next: dispatcher and tests.
