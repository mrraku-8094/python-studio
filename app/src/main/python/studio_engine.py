import contextlib
import io
import json
import traceback


def run_code(source):
    stdout = io.StringIO()
    stderr = io.StringIO()
    success = True

    namespace = {"__name__": "__main__"}

    try:
        compiled = compile(source or "", "<editor>", "exec")

        with contextlib.redirect_stdout(stdout):
            with contextlib.redirect_stderr(stderr):
                exec(compiled, namespace, namespace)

    except Exception:
        success = False
        traceback.print_exc(file=stderr)

    return json.dumps({
        "success": success,
        "stdout": stdout.getvalue(),
        "stderr": stderr.getvalue()
    })
