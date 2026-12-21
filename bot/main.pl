:- use_module(library(socket)).
:- use_module(protocol).
:- use_module(moderation).
:- initialization(main, main).

main(Args) :-
    ( options(Args, Room, Me, Host, Port) ->
        setup_call_cleanup(
            tcp_connect(Host:Port, Stream, []),
            session(Stream, Room, Me),
            close(Stream))
    ; writeln(user_error, "Запуск: swipl -q main.pl Комната [Ник [Хост Порт]]"),
      halt(2)
    ).

options([Room], Room, "Модератор", localhost, 5555).
options([Room,Nick], Room, Me, localhost, 5555) :- atom_string(Nick, Me).
options([Room,Nick,Host,P], Room, Me, Host, Port) :-
    atom_string(Nick, Me), atom_number(P, Port).

session(Stream, Room, Me) :-
    stream_pair(Stream, In, Out),
    set_stream(In, encoding(utf8)),
    set_stream(Out, encoding(utf8)),
    reset,
    format(Out, "войти как ~s~n", [Me]),
    flush_output(Out),
    expect_ok(In, Out, Me),
    format(Out, "зайти в комнату ~w~n", [Room]),
    flush_output(Out),
    expect_ok(In, Out, Me),
    send_line(Out, "кто в комнате"),
    listen(In, Out, Me).

expect_ok(In, Out, Me) :-
    read_event(In, Event),
    ( Event = ok(Text) -> writeln(Text)
    ; Event = error(Reason) -> throw(error(server(Reason), _))
    ; react(Event, Out, Me), expect_ok(In, Out, Me)
    ).

read_event(In, Event) :-
    read_line_to_string(In, Line),
    ( Line == end_of_file -> throw(error(connection_closed, _))
    ; parse_line(Line, Event) -> true
    ; Event = ignored
    ).

listen(In, Out, Me) :-
    read_event(In, Event),
    react(Event, Out, Me),
    listen(In, Out, Me).

react(Event, Out, Me) :-
    ( Event = error(Text) -> writeln(user_error, Text)
    ; Event = admin(Room,Me,Status) -> format("~s, права администратора ~w~n", [Room,Status])
    ; true ),
    handle(Me, Event, Commands),
    maplist(send_line(Out), Commands).

send_line(Out, Line) :-
    format(Out, "~s~n", [Line]),
    flush_output(Out).
