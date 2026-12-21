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

status(on) --> "on".
status(off) --> "off".
names([N|Ns]) --> " ", name(N), names(Ns).
names([]) --> [].

name(Name) -->
    string_without(" :", Codes),
    { Codes = [_|_], string_codes(Name, Codes) }.

rest(Text) --> remainder(Codes), { string_codes(Text, Codes) }.
