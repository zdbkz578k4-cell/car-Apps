"""Where the film's big things are: the filmed screens, the drawn cabin, the pictures. DARB_FILM, or out/ beside this."""
import os
def folder(): return os.path.join(os.environ.get('DARB_FILM') or os.path.join(os.path.dirname(os.path.abspath(__file__)),'out'),'')
