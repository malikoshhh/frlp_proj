:- module(protocol, [parse_line/2]).
:- use_module(library(dcg/basics)).

parse_line(Line, Event) :-
    string_codes(Line, Codes),
    once(phrase(event(Event), Codes)).

event(ok(Text))       --> "OK ", rest(Text).
event(error(Text))    --> "ERR ", rest(Text).
event(join(R,N))      --> "JOIN ", name(R), " ", name(N).
event(leave(R,N))     --> "LEAVE ", name(R), " ", name(N).
event(admin(R,N,S))   --> "ADMIN ", name(R), " ", name(N), " ", status(S).
event(msg(R,N,Text))  --> "MSG ", name(R), " ", name(N), ": ", rest(Text).
event(users(R,Ns))    --> "USERS ", name(R), names(Ns).

event(policy(R,O,M,A,L,F)) -->
    "POLICY ", name(R), " ", name(O), " ", name(M), " ", csv(A), " ", csv(L), " ", csv(F).
event(restore(R,N,P,At)) -->
    "RESTORE ", name(R), " ", name(N), " ", integer(P), " ", integer(At).
event(reset(R,N)) --> "RESET ", name(R), " ", name(N).

csv(List) --> name(S), { (S == "-" -> List=[] ; split_string(S,",","",List)) }.

status(on) --> "on".
status(off) --> "off".
names([N|Ns]) --> " ", name(N), names(Ns).
names([]) --> [].

name(Name) -->
    string_without(" :", Codes),
    { Codes = [_|_], string_codes(Name, Codes) }.

rest(Text) --> remainder(Codes), { string_codes(Text, Codes) }.
