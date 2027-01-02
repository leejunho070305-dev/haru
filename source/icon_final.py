"""네 가지 하루: 홈(노랑), 플래너(파랑), 일기(분홍), 가계부(초록)."""
ART='<path d="M244 244H116a128 128 0 0 1 128-128Z" fill="#ffc42e"/><path d="M268 244V116h64a64 64 0 0 1 0 128Z" fill="#5b78d6"/><path d="M244 268v64a64 64 0 1 1-64-64Z" fill="#ff8fab"/><path d="M268 268h128a128 128 0 0 1-128 128Z" fill="#35b985"/>'
svg=lambda rx=0:f'<svg viewBox="0 0 512 512" xmlns="http://www.w3.org/2000/svg" style="display:block;width:100%"><rect width="512" height="512" rx="{rx}" fill="#fff"/>{ART}</svg>'
