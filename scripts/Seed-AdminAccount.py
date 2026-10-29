"""Manual SQL*Plus seed input adapter. No DB action occurs on import or --help.

Uses existing Oracle external authentication/wallet; never reads app datasource.
All account input and SQL*Plus output stay in memory, not files or command args.
"""
import argparse
import getpass
import re
import subprocess
import sys
import warnings
from pathlib import Path


def hex_input(value, max_chars):
    if not value or len(value) > max_chars or any(ord(c) < 32 or ord(c) == 127 for c in value):
        raise ValueError('Invalid input length or control character.')
    return value.encode('utf-8').hex().upper()


def build_input(alias, login, password, name):
    if not re.fullmatch(r'[A-Za-z0-9_.-]+', alias):
        raise ValueError('Use a configured TNS alias, not a connection string.')
    if not re.fullmatch(r'[a-z0-9][a-z0-9_.-]{0,49}', login):
        raise ValueError('Login ID must match the documented lowercase ASCII format.')
    if not name.strip():
        raise ValueError('Name cannot be blank.')
    values = [hex_input(login, 50), hex_input(password, 100), hex_input(name, 100)]
    binds = ['seed_login_id', 'seed_password', 'seed_name']
    # Only validated alias and hex digits enter command/SQL text. Quotes, ampersands,
    # slashes and Unicode input remain data, reconstructed in Oracle as AL32UTF8.
    setup = [
        'WHENEVER OSERROR EXIT FAILURE ROLLBACK',
        'WHENEVER SQLERROR EXIT FAILURE ROLLBACK',
        'SET ECHO OFF', 'SET VERIFY OFF', 'SET DEFINE OFF',
        'SET FEEDBACK OFF', 'SET SERVEROUTPUT ON', 'SPOOL OFF',
        'CONNECT /@' + alias,
        # CONNECT can execute login.sql/glogin.sql. Reset output before input binds.
        'SET ECHO OFF', 'SET VERIFY OFF', 'SET DEFINE OFF', 'SPOOL OFF',
        'WHENEVER OSERROR EXIT FAILURE ROLLBACK',
        'WHENEVER SQLERROR EXIT FAILURE ROLLBACK',
    ]
    for bind, value in zip(binds, values):
        setup += [f'VARIABLE {bind} VARCHAR2(4000)',
                  'BEGIN',
                  f"  :{bind} := UTL_I18N.RAW_TO_CHAR(HEXTORAW('{value}'), 'AL32UTF8');",
                  f"  IF :{bind} IS NULL OR RAWTOHEX(UTL_I18N.STRING_TO_RAW(:{bind}, 'AL32UTF8')) <> '{value}' THEN",
                  "    RAISE_APPLICATION_ERROR(-20030, 'Character set round-trip failed.');",
                  '  END IF;', 'END;', '/']
    script = (Path(__file__).resolve().parents[1] / 'sql/admin-account/002-seed-admin-account.sql').read_text(encoding='utf-8')
    return '\n'.join(setup) + '\n' + script + '\n'


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--tns-alias', required=True, help='Existing external-auth/wallet TNS alias')
    parser.add_argument('--sqlplus', default='sqlplus', help='SQL*Plus executable path')
    args = parser.parse_args()
    if not sys.stdin.isatty():
        parser.error('An interactive terminal is required; do not redirect credentials.')
    try:
        # getpass normally falls back to visible input without a terminal: reject it.
        with warnings.catch_warnings():
            warnings.simplefilter('error', getpass.GetPassWarning)
            login = getpass.getpass('Administrator login ID (hidden): ')
            password = getpass.getpass('Administrator password (hidden): ')
            confirmation = getpass.getpass('Repeat password (hidden): ')
            name = getpass.getpass('Administrator name (hidden): ')
        if password != confirmation:
            raise ValueError('Password confirmation differs.')
        payload = build_input(args.tns_alias, login, password, name)
        result = subprocess.run([args.sqlplus, '-L', '-S', '/nolog'],
                                input=payload.encode('ascii'), stdout=subprocess.PIPE,
                                stderr=subprocess.PIPE, check=False)
        output = result.stdout.decode('ascii', errors='replace')
        markers = {line.strip() for line in output.splitlines()}
        outcomes = markers & {'ADMIN_SEED_CREATED', 'ADMIN_SEED_EXISTS_UNCHANGED'}
        if (result.returncode != 0 or len(outcomes) != 1 or
                'ADMIN_SEED_COMMIT_COMPLETED' not in markers or
                re.search(r'(?:ORA|SP2|PLS|TNS)-\d+', output + result.stderr.decode('ascii', errors='replace'))):
            print('ADMIN_SEED_FAILED: output suppressed; verify transaction/account state privately.', file=sys.stderr)
            return 1
        print(next(iter(outcomes)))
        print('ADMIN_SEED_COMMIT_COMPLETED')
        return 0
    except (ValueError, UnicodeError, OSError, getpass.GetPassWarning):
        print('ADMIN_SEED_FAILED: input, client or encoding error; details suppressed.', file=sys.stderr)
        return 1
    except (EOFError, KeyboardInterrupt):
        print('ADMIN_SEED_CANCELLED: verify state if SQL*Plus had already started.', file=sys.stderr)
        return 1


if __name__ == '__main__':
    raise SystemExit(main())
