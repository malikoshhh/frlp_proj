:- module(moderation, [reset/0, handle/3, present/2, score/4, enabled/1, points/4]).
:- use_module(filters).
:- use_module(planner).
:- dynamic present/2, score/4, enabled/1, rules/3, recent/5, record/3.

reset :-
    retractall(present(_,_)), retractall(enabled(_)), retractall(rules(_,_,_)),
    clear(_,_).

clear(R,K) :-
    retractall(score(R,K,_,_)), retractall(recent(R,K,_,_,_)), retractall(record(R,K,_)).

remember(R,N) :- (present(R,N) -> true ; assertz(present(R,N))).

handle(Me, Event, Commands) :-
    ( update(Event, Me, Commands) -> true ; Commands = [] ).

update(join(R,N), Me, Commands) :-
    remember(R,N),
    ( N == Me ->
        format(string(Line),"написать в ~s: Привет! Я бот для модерации чата. Чтобы я начал следить за порядком, владелец комнаты может написать /admin ~s",[R,Me]),
        Commands = [Line]
    ; Commands = [] ).
update(users(R,Ns), _, []) :-
    retractall(present(R,_)), maplist(remember(R), Ns).
update(leave(R,N), Me, []) :-
    retractall(present(R,N)),
    ( retract(rules(R,[O|Admins],Policy)) ->
        string_lower(N,K), delete(Admins,K,Rest), assertz(rules(R,[O|Rest],Policy))
    ; true ),
    ( N == Me -> retractall(enabled(R)), retractall(present(R,_)), clear(R,_) ; true ).
update(admin(R,Me,Status), Me, []) :-
    retractall(enabled(R)),
    ( Status == on -> retractall(score(R,_,_,_)), assertz(enabled(R)) ; retractall(recent(R,_,_,_,_)) ).
update(policy(R,O,M,A,L,F), _, []) :-
    retractall(rules(R,_,_)), assertz(rules(R,[O|A],policy(M,L,F))).
update(reset(R,N), _, []) :- string_lower(N,K), clear(R,K).
update(restore(R,K,P,Millis), _, []) :-
    enabled(R), At is Millis / 1000,
    retractall(score(R,K,_,_)), assertz(score(R,K,P,At)).
update(msg(R,N,Text), Me, Commands) :-
    N \== Me, enabled(R), present(R,Me),
    rules(R,Staff,Policy), string_lower(N,K), \+ memberchk(K,Staff),
    get_time(T), window(R,K,Text,T,Recent),
    findall(User, (present(R,User), User \== N), Members),
    violations(Text,Policy,Recent,Members,Issues),
    Issues \== [],
    pairs_keys_values(Issues,Values,Reasons), sum_list(Values,Delta),
    points(R,K,T,Old), P is Old+Delta,
    retractall(score(R,K,_,_)), assertz(score(R,K,P,T)),
    atomics_to_string(Reasons,", ",Why),
    (retract(record(R,K,Prev)) -> true ; Prev=[]),
    trim_history([Why|Prev],Last), assertz(record(R,K,Last)),
    (P >= 10 -> history(R,K,Summary) ; Summary=Why),
    format(string(Detail),"Баллы ~d (+~d). ~s",[P,Delta,Summary]),
    format(string(Report),"/mod ~s score ~s ~d ~s",[R,N,P,Why]),
    plan(P, Actions, _), maplist(command(R,N,Detail),Actions,Steps),
    Commands = [Report|Steps].

trim_history(List,Last) :- (length(Last,5), append(Last,_,List) -> true ; Last=List).
history(R,K,H) :- (record(R,K,L) -> atomics_to_string(L," / ",H) ; H="нет").

points(R,K,T,P) :-
    (score(R,K,Base,At) -> P is max(0,Base-max(0,floor((T-At)/600))) ; P=0).

window(R,K,Text,T,Recent) :-
    findall(item(Age,L,C),
            (recent(R,K,At,L,C), Age is T-At, Age =< 10), Recent),
    forall((recent(R,U,At,_,_), T-At > 10),retractall(recent(R,U,At,_,_))),
    string_lower(Text,Lower), hosts(Text,Hosts), length(Hosts,Count),
    assertz(recent(R,K,T,Lower,Count)).

command(R,N,D,private,S) :-
    format(string(S),"предупредить лично ~s в ~s: Предупреждение в ~s. ~s",[N,R,R,D]).
command(R,N,D,public,S) :-
    format(string(S),"предупредить публично ~s в ~s: ~s, предупреждение. ~s",[N,R,N,D]).
command(R,N,D,mute60,S) :- format(string(S),"/mod ~s mute ~s 60 ~s",[R,N,D]).
command(R,N,D,mute300,S) :- format(string(S),"/mod ~s mute ~s 300 ~s",[R,N,D]).
command(R,N,D,ban,S) :- format(string(S),"/mod ~s ban ~s ~s",[R,N,D]).
