:- module(planner, [plan/3]).
:- use_module(library(ordsets)).

action(private, 1, [address]).
action(public, 2, [address,room]).
action(mute60, 3, [pause]).
action(mute300, 5, [long,pause]).
action(ban, 9, [address,exclude,long,pause]).

goals(P,G) :-
    ( P >= 10 -> G = [address,exclude]
    ; P >= 7  -> G = [address,long]
    ; P >= 5  -> G = [address,pause]
    ; P >= 3  -> G = [address,room]
    ; G = [address] ).

heuristic([], 0).
heuristic([Goal|Goals], H) :-
    findall(C, (action(_,C,Effects),memberchk(Goal,Effects)), Costs),
    min_list(Costs, Min),
    heuristic(Goals, Rest),
    H is max(Min, Rest).

plan(Points, Actions, Cost) :-
    goals(Points, Goals),
    heuristic(Goals, H),
    search([H-node(0,Goals,[])], [], Reversed, Cost),
    reverse(Reversed, Actions).

search([_-node(Cost,[],Path)|_], _, Path, Cost) :- !.
search([_-node(G,Need,Path)|Queue], Seen, Result, Cost) :-
    ( memberchk(Need, Seen) ->
        search(Queue, Seen, Result, Cost)
    ; findall(F-node(G1,Left,[A|Path]),
              ( action(A, Price, Effects),
                ord_subtract(Need, Effects, Left), Left \== Need,
                G1 is G + Price, heuristic(Left,H), F is G1 + H ),
              Next),
      append(Queue, Next, All),
      keysort(All, Sorted),
      search(Sorted, [Need|Seen], Result, Cost)
    ).
