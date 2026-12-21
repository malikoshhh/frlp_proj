:- module(filters, [violations/4, violations/5, hosts/2]).
:- use_module(language).
:- use_module(insults).
:- use_module(library(pcre)).

hosts(Text, Hosts) :-
    string_lower(Text, Lower),
    re_foldl(collect, "(?:https?://)?(?<host>[a-zа-яё0-9-]+(?:[.][a-zа-яё0-9-]+)*[.](?:[a-zа-яё]{2,}|[0-9]{1,3}))", Lower, [], Hosts, []).
collect(M, Acc, [M.host|Acc]).

matches(Host, Domains) :-
    member(D, Domains),
    ( Host == D ; string_concat(".",D,Suffix), sub_string(Host,_,_,0,Suffix) ), !.

blocked(policy(Mode,Allow,Forbid), Host) :-
    ( Mode == "admins" ; matches(Host,Forbid)
    ; Mode == "trusted", \+ matches(Host,Allow) ).

violations(Text, Policy, Recent, Issues) :-
    violations(Text, Policy, Recent, [], Issues).

violations(Text, Policy, Recent, Members, Issues) :-
    hosts(Text,Hosts),
    string_lower(Text,Lower),
    findall(Points-Reason, issue(Text,Lower,Hosts,Policy,Recent,Points,Reason), Other),
    ( insult(Text,Members) -> Issues = [3-"оскорбление"|Other] ; Issues = Other ).

issue(T,_,_,_,_,1,"мат") :- offensive(T).
issue(T,_,_,_,_,1,"капс") :-
    string_codes(T,Cs), include(alpha,Cs,Letters),
    length(Letters,N), N >= 10, include(upper,Letters,Upper), length(Upper,K), K*10 >= N*9.
issue(_,_,Hosts,Policy,_,2,"запрещённая ссылка") :-
    once((member(H,Hosts),blocked(Policy,H))).
issue(_,_,Hosts,_,Recent,3,"рассылка ссылок") :-
    Hosts \== [], maplist(link_count,Recent,Counts), sum_list(Counts,Old),
    length(Hosts,Now), Old+Now >= 3.
issue(_,L,_,_,Recent,2,"повтор") :-
    include(same(L),Recent,Matches), length(Matches,N), N >= 2.
issue(_,_,_,_,Recent,2,"флуд") :-
    include(fast,Recent,Fast), length(Fast,N), N >= 4.

alpha(C) :- code_type(C,alpha).
upper(C) :- code_type(C,upper).
fast(item(Age,_,_)) :- Age =< 3.
same(L,item(_,L,_)).
link_count(item(_,_,Count),Count).
